package com.leleu.player.core.design.component

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.leleu.player.R
import com.leleu.player.core.design.theme.LeleuTheme
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/**
 * As três animações internas da logo, tocadas em ciclo FIFO a cada toque:
 * 1º toque → [Greeting] (piscada + balanço de cabeça/cabelo/fone),
 * 2º → [Rhythm] (balanço rítmico + bounce + pulso do fone/cabelo),
 * 3º → [Celebration] (giro/salto + brilho radial + pontos orbitando),
 * 4º → [Greeting] novamente.
 *
 * Cada toque dispara uma execução finita. Toques durante uma animação são
 * ignorados para não empilhar trabalho no frame.
 */
enum class LogoAnimationStep {
    Greeting,
    Rhythm,
    Celebration
}

/**
 * Controlador leve: um [Animatable] para o progresso e outro para a abertura
 * dos olhos. As layers leem os valores diretamente em `graphicsLayer`/`Canvas`,
 * então a animação não recomputa a árvore de composição a cada frame.
 */
@Stable
class LogoAnimationController internal constructor(
    private val scope: CoroutineScope
) {
    private val progress = Animatable(0f)
    private val eyeOpenness = Animatable(1f)

    var activeStep: LogoAnimationStep? by mutableStateOf(null)
        private set

    private var nextIndex = 0
    private var job: Job? = null

    val isAnimating: Boolean
        get() = activeStep != null

    /** Progresso 0..1 lido apenas dentro de `graphicsLayer`/`Canvas`. */
    val animationProgress: Float
        get() = progress.value

    /** 1 = olhos abertos; ~0 = olhos fechados. */
    val eyeOpennessValue: Float
        get() = eyeOpenness.value

    /** Próxima animação da fila FIFO. */
    fun playNext() {
        if (isAnimating) return
        play(LogoAnimationStep.entries[nextIndex])
        nextIndex = (nextIndex + 1) % LogoAnimationStep.entries.size
    }

    /** Executa uma animação específica (usada pelo splash). */
    fun play(step: LogoAnimationStep) {
        if (isAnimating) return
        activeStep = step

        job = scope.launch {
            progress.snapTo(0f)
            eyeOpenness.snapTo(1f)

            val spec = when (step) {
                LogoAnimationStep.Greeting -> tween<Float>(
                    durationMillis = 620,
                    easing = FastOutSlowInEasing
                )

                LogoAnimationStep.Rhythm -> tween<Float>(
                    durationMillis = 780,
                    easing = LinearEasing
                )

                LogoAnimationStep.Celebration -> tween<Float>(
                    durationMillis = 820,
                    easing = FastOutSlowInEasing
                )
            }

            val progressJob = launch {
                progress.animateTo(1f, spec)
            }

            when (step) {
                LogoAnimationStep.Greeting -> {
                    // Duas piscadas curtas, como um "oi" expressivo.
                    launch { blink(startMillis = 110L) }
                    launch { blink(startMillis = 400L) }
                }

                LogoAnimationStep.Rhythm -> {
                    launch { blink(startMillis = 250L, closeMillis = 60L, openMillis = 80L) }
                }

                LogoAnimationStep.Celebration -> {
                    launch { blink(startMillis = 120L, closeMillis = 70L, openMillis = 90L) }
                }
            }

            progressJob.join()
            activeStep = null
            progress.snapTo(0f)
            eyeOpenness.snapTo(1f)
        }
    }

    private suspend fun blink(
        startMillis: Long,
        closeMillis: Long = 70L,
        openMillis: Long = 100L
    ) {
        delay(startMillis)
        eyeOpenness.animateTo(
            0.06f,
            tween(closeMillis.toInt(), easing = FastOutSlowInEasing)
        )
        eyeOpenness.animateTo(
            1f,
            tween(openMillis.toInt(), easing = FastOutSlowInEasing)
        )
    }

    fun cancel() {
        job?.cancel()
        job = null
        activeStep = null
        // Os valores só são lidos quando activeStep != null; a próxima execução
        // faz snapTo(0f/1f), então não é preciso suspendender aqui.
    }
}

@Composable
fun rememberLogoAnimationController(): LogoAnimationController {
    val scope = rememberCoroutineScope()
    val controller = remember(scope) { LogoAnimationController(scope) }
    DisposableEffect(controller) {
        onDispose { controller.cancel() }
    }
    return controller
}

/**
 * Desenha a marca original empilhando as 5 camadas extraídas do vetor
 * oficial. Em repouso a composição é idêntica a `ic_leleu_brand.xml`.
 *
 * O brilho de celebração usa `MaterialTheme.colorScheme.primary`, seguindo
 * automaticamente a paleta ativa.
 */
@Composable
fun AnimatedLogoMark(
    controller: LogoAnimationController?,
    modifier: Modifier = Modifier,
    size: Dp = 42.dp
) {
    val colors = LeleuTheme.colors
    val primary = MaterialTheme.colorScheme.primary
    val shape = RoundedCornerShape(13.dp)

    Box(
        modifier = modifier
            .size(size)
            .shadow(
                elevation = 6.dp,
                shape = shape,
                ambientColor = colors.accent.copy(alpha = 0.20f),
                spotColor = colors.accent.copy(alpha = 0.28f)
            )
            .clip(shape)
            .clipToBounds()
            .border(1.dp, colors.outline.copy(alpha = 0.55f), shape),
        contentAlignment = Alignment.Center
    ) {
        LayerImage(R.drawable.ic_leleu_logo_background)

        if (controller != null) {
            Canvas(Modifier.fillMaxSize()) {
                val step = controller.activeStep ?: return@Canvas
                val p = controller.animationProgress.coerceIn(0f, 1f)
                val envelope = sin(PI.toFloat() * p)
                if (envelope <= 0f) return@Canvas

                when (step) {
                    LogoAnimationStep.Greeting,
                    LogoAnimationStep.Rhythm -> {
                        drawCircle(
                            color = colors.accent.copy(alpha = 0.14f * envelope),
                            radius = this.size.minDimension * (0.52f + 0.08f * envelope),
                            center = center
                        )
                    }

                    LogoAnimationStep.Celebration -> {
                        val radius = this.size.minDimension * 0.82f
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(
                                    primary.copy(alpha = 0.48f * envelope),
                                    primary.copy(alpha = 0.16f * envelope),
                                    Color.Transparent
                                ),
                                center = center,
                                radius = radius
                            ),
                            radius = radius,
                            center = center
                        )
                        repeat(6) { index ->
                            val angle = (index / 6f) * 2f * PI.toFloat() +
                                (1f - p) * PI.toFloat()
                            val orbit = this.size.minDimension * (0.43f + 0.10f * envelope)
                            drawCircle(
                                color = primary.copy(alpha = 0.78f * envelope),
                                radius = this.size.minDimension * 0.018f * envelope,
                                center = Offset(
                                    x = center.x + orbit * cos(angle),
                                    y = center.y + orbit * sin(angle)
                                )
                            )
                        }
                    }
                }
            }
        }

        // Personagem inteiro: recebe o movimento global (swing/bounce/giro).
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    val step = controller?.activeStep ?: return@graphicsLayer
                    val p = controller.animationProgress.coerceIn(0f, 1f)
                    val envelope = sin(PI.toFloat() * p)

                    when (step) {
                        LogoAnimationStep.Greeting -> {
                            rotationZ = -5f * envelope
                            translationY = -4.dp.toPx() * envelope
                        }

                        LogoAnimationStep.Rhythm -> {
                            val wave = sin(p * PI.toFloat() * 6f)
                            rotationZ = 9f * wave * envelope
                            translationX = 5.dp.toPx() * wave * envelope
                            translationY = -8.dp.toPx() * abs(wave) * envelope
                        }

                        LogoAnimationStep.Celebration -> {
                            val jump = sin(PI.toFloat() * p)
                            val scale = 1f + 0.08f * jump
                            scaleX = scale
                            scaleY = scale
                            rotationZ = 360f * p
                            translationY = -16.dp.toPx() * jump
                        }
                    }
                },
            contentAlignment = Alignment.Center
        ) {
            // Fone: acompanha o balanço e pulsa levemente no ritmo.
            LayerImage(
                resId = R.drawable.ic_leleu_logo_headphones,
                modifier = Modifier.graphicsLayer {
                    applyLayerMotion(controller, weight = 0.75f, pulse = 0.05f)
                }
            )

            // Cabelo: vai um pouco além da cabeça, como se tivesse inércia.
            LayerImage(
                resId = R.drawable.ic_leleu_logo_hair,
                modifier = Modifier.graphicsLayer {
                    applyLayerMotion(controller, weight = 1.15f, pulse = 0.025f)
                }
            )

            // Rosto/corpo.
            LayerImage(
                resId = R.drawable.ic_leleu_logo_body,
                modifier = Modifier.graphicsLayer {
                    applyLayerMotion(controller, weight = 1f)
                }
            )

            // Olhos: mesmo balanço do rosto + piscada vertical no lugar certo.
            LayerImage(
                resId = R.drawable.ic_leleu_logo_eyes,
                modifier = Modifier.graphicsLayer {
                    applyLayerMotion(controller, weight = 1f)
                    transformOrigin = TransformOrigin(0.5f, 0.523f)
                    val openness = controller
                        ?.takeIf { it.activeStep != null }
                        ?.eyeOpennessValue
                        ?: 1f
                    scaleY *= openness
                }
            )
        }
    }
}

@Composable
private fun LayerImage(resId: Int, modifier: Modifier = Modifier) {
    Image(
        painter = painterResource(resId),
        contentDescription = null,
        contentScale = ContentScale.Fit,
        modifier = modifier.fillMaxSize()
    )
}

/** Movimento pequeno e proporcional de cada camada dentro do personagem. */
private fun GraphicsLayerScope.applyLayerMotion(
    controller: LogoAnimationController?,
    weight: Float,
    pulse: Float = 0f
) {
    val step = controller?.activeStep ?: return
    val p = controller.animationProgress.coerceIn(0f, 1f)
    val envelope = sin(PI.toFloat() * p)

    when (step) {
        LogoAnimationStep.Greeting -> {
            rotationZ = -4f * weight * envelope
            translationX = 1.5.dp.toPx() * weight * sin(p * 2f * PI.toFloat())
            translationY = -1.dp.toPx() * weight * envelope
        }

        LogoAnimationStep.Rhythm -> {
            val wave = sin(p * PI.toFloat() * 6f)
            rotationZ = 5f * weight * wave * envelope
            translationX = 2.dp.toPx() * weight * wave * envelope
            val scale = 1f + pulse * envelope
            scaleX = scale
            scaleY = scale
        }

        LogoAnimationStep.Celebration -> {
            val scale = 1f + pulse * 0.5f * envelope
            scaleX = scale
            scaleY = scale
        }
    }
}
