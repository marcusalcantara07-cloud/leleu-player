package com.leleu.player.feature.playback.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.leleu.player.core.design.theme.LeleuTheme
import com.leleu.player.playback.visualizer.AudioVisualizerBridge
import com.leleu.player.playback.visualizer.VisualizerFft

private const val BAR_COUNT = 28
private const val FADE_IN_MS = 300
private const val FADE_OUT_MS = 800

/**
 * Visualizador de áudio reativo via ExoPlayer AudioProcessor (sem permissão RECORD_AUDIO).
 *
 * Captura dados PCM 16-bit diretamente do pipeline do ExoPlayer, analisa em 28 bandas
 * logarítmicas via FFT (1024 pontos) com equalização de ganho e suavização assimétrica
 * (attack rápido e decay suave). Pausa automaticamente quando o app vai para segundo plano
 * ou durante o gesto de arrastar o player para baixo.
 */
@Composable
fun AudioVisualizer(
    isPlaying: Boolean,
    enabled: Boolean,
    isDraggingState: State<Boolean>? = null,
    isDragging: Boolean = false,
    modifier: Modifier = Modifier,
    barColor: Color? = null
) {
    val lifecycleOwner = LocalLifecycleOwner.current
    val colors = LeleuTheme.colors

    var isForeground by remember(lifecycleOwner) {
        mutableStateOf(lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED))
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> isForeground = true
                Lifecycle.Event.ON_PAUSE, Lifecycle.Event.ON_STOP -> isForeground = false
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val dragging = isDraggingState?.value ?: isDragging
    val isUiActive = isForeground && !dragging

    DisposableEffect(isUiActive, enabled, isPlaying) {
        AudioVisualizerBridge.isUiActive = isUiActive
        AudioVisualizerBridge.isEnabled = enabled
        AudioVisualizerBridge.isPlaying = isPlaying
        onDispose {
            AudioVisualizerBridge.isUiActive = false
        }
    }

    val fadeAlpha = remember { Animatable(0f) }
    LaunchedEffect(enabled, isPlaying) {
        val targetAlpha = if (enabled && isPlaying) 1f else 0f
        val durationMs = if (targetAlpha > 0f) FADE_IN_MS else FADE_OUT_MS
        fadeAlpha.animateTo(
            targetValue = targetAlpha,
            animationSpec = tween(durationMillis = durationMs)
        )
    }

    val fft = remember { VisualizerFft(AudioVisualizerBridge.BUFFER_SIZE, BAR_COUNT) }
    val samplesBuffer = remember { FloatArray(AudioVisualizerBridge.BUFFER_SIZE) }
    var displayedLevels by remember { mutableStateOf(FloatArray(BAR_COUNT) { 0.08f }) }

    LaunchedEffect(enabled, isPlaying, isUiActive) {
        if (!enabled) {
            displayedLevels = FloatArray(BAR_COUNT) { 0.08f }
            return@LaunchedEffect
        }
        // Pausado, em segundo plano ou durante o arraste: congela o último quadro.
        // O fade-out do Canvas continua acontecendo sem rodar FFT por frame.
        if (!isPlaying || !isUiActive) {
            return@LaunchedEffect
        }

        var currentLevels = displayedLevels.copyOf()
        while (true) {
            withFrameNanos {
                val hasAudio = AudioVisualizerBridge.readLatestSamples(samplesBuffer)
                val spectrum = if (hasAudio && isPlaying) {
                    fft.process(samplesBuffer)
                } else null

                val target = spectrum?.bands ?: FloatArray(BAR_COUNT) { 0.08f }
                currentLevels = fft.smoothLevels(target = target, current = currentLevels)
                displayedLevels = currentLevels
            }
        }
    }

    if (!enabled) return

    val topColor = barColor ?: colors.accent
    val bottomColor = colors.secondaryBlue.takeIf { it != topColor } ?: colors.accent
    val barBrush = remember(topColor, bottomColor) {
        Brush.verticalGradient(
            colors = listOf(topColor, bottomColor)
        )
    }

    Canvas(
        modifier = modifier.graphicsLayer {
            alpha = fadeAlpha.value
        }
    ) {
        if (fadeAlpha.value <= 0.001f) return@Canvas
        val count = displayedLevels.size
        if (count == 0) return@Canvas
        val totalWidth = size.width
        val slotWidth = totalWidth / count
        val barWidth = (slotWidth * 0.60f).coerceAtLeast(3f)
        val maxHeight = size.height
        val corner = CornerRadius(barWidth / 2f, barWidth / 2f)

        for (i in 0 until count) {
            val level = displayedLevels[i].coerceIn(0.08f, 1f)
            val barHeight = (maxHeight * level).coerceAtLeast(barWidth)
            val left = i * slotWidth + (slotWidth - barWidth) / 2f
            val top = (maxHeight - barHeight) / 2f
            drawRoundRect(
                brush = barBrush,
                topLeft = Offset(left, top),
                size = Size(barWidth, barHeight),
                cornerRadius = corner
            )
        }
    }
}
