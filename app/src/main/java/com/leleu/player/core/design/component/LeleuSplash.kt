package com.leleu.player.core.design.component

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.leleu.player.R
import com.leleu.player.core.design.theme.LeleuTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

internal const val SPLASH_VISIBLE_DURATION_MS = 220L
internal const val SPLASH_FADE_OUT_DURATION_MS = 130L
internal const val SPLASH_TOTAL_DURATION_MS = SPLASH_VISIBLE_DURATION_MS + SPLASH_FADE_OUT_DURATION_MS

/**
 * Controlador de estado da splash no cold start.
 * Garante que a splash roda no máximo uma vez por processo e nunca reativa em recomposições.
 */
internal class ColdStartSplashState(initialShown: Boolean = false) {
    var hasStarted by mutableStateOf(initialShown)
        private set
    var isOverlayMounted by mutableStateOf(!initialShown)
        private set
    var isContentVisible by mutableStateOf(!initialShown)
        private set

    fun markStarted() {
        hasStarted = true
    }

    fun startFadeOut() {
        isContentVisible = false
    }

    fun finish() {
        hasStarted = true
        isContentVisible = false
        isOverlayMounted = false
    }

    suspend fun runLifecycle(
        wait: suspend (Long) -> Unit = { delay(it) }
    ) {
        if (hasStarted) {
            finish()
            return
        }
        markStarted()
        try {
            wait(SPLASH_VISIBLE_DURATION_MS)
            startFadeOut()
            wait(SPLASH_FADE_OUT_DURATION_MS)
        } finally {
            finish()
        }
    }
}

/**
 * Entrada ultra rápida da logo ao abrir o app (apenas no cold start).
 * Duração total máxima de 350 ms (220 ms visível + 130 ms de fade-out).
 * Não bloqueia toques na biblioteca e é removida da composição ao finalizar.
 */
@Composable
fun LeleuSplashOverlay(
    onFinished: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LeleuTheme.colors
    val scale = remember { Animatable(0.74f) }
    val alpha = remember { Animatable(0f) }
    val rotation = remember { Animatable(-7f) }
    val lift = remember { Animatable(10f) }
    val logoController = rememberLogoAnimationController()
    var visible by remember { mutableStateOf(true) }

    // Timer de encerramento independente da animação da logo: nunca fica preso mesmo se cancelado.
    LaunchedEffect(Unit) {
        try {
            delay(SPLASH_VISIBLE_DURATION_MS)
            visible = false
            delay(SPLASH_FADE_OUT_DURATION_MS)
        } finally {
            onFinished()
        }
    }

    LaunchedEffect(logoController) {
        logoController.play(LogoAnimationStep.Greeting)
    }

    LaunchedEffect(Unit) {
        launch {
            scale.animateTo(
                targetValue = 1f,
                animationSpec = spring(dampingRatio = 0.6f, stiffness = 800f)
            )
        }
        launch {
            alpha.animateTo(targetValue = 1f, animationSpec = tween(150))
        }
        launch {
            rotation.animateTo(
                targetValue = 0f,
                animationSpec = tween(200, easing = FastOutSlowInEasing)
            )
        }
        launch {
            lift.animateTo(
                targetValue = 0f,
                animationSpec = tween(200, easing = FastOutSlowInEasing)
            )
        }
    }

    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(60)),
        exit = fadeOut(tween(SPLASH_FADE_OUT_DURATION_MS.toInt())),
        modifier = modifier.fillMaxSize()
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        listOf(colors.background, colors.backgroundDeep)
                    )
                ),
            contentAlignment = Alignment.Center
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Box(
                    modifier = Modifier.graphicsLayer {
                        scaleX = scale.value
                        scaleY = scale.value
                        rotationZ = rotation.value
                        this.alpha = alpha.value
                    }
                ) {
                    AnimatedLogoMark(
                        controller = logoController,
                        size = 96.dp
                    )
                }

                Spacer(Modifier.height(26.dp))

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.graphicsLayer {
                        this.alpha = alpha.value
                        translationY = lift.value.dp.toPx()
                    }
                ) {
                    Text(
                        text = stringResource(R.string.brand_name),
                        style = MaterialTheme.typography.headlineMedium.copy(
                            fontWeight = FontWeight.Black,
                            letterSpacing = 7.sp
                        ),
                        color = colors.textPrimary
                    )
                    Text(
                        text = stringResource(R.string.brand_subtitle),
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 8.sp
                        ),
                        color = colors.accent
                    )
                }
            }
        }
    }
}
