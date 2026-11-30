package com.leleu.player.core.design.component

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import com.leleu.player.core.design.modifier.halftone
import com.leleu.player.core.design.theme.LeleuTheme

private val WaveformHeights = floatArrayOf(0.16f, 0.30f, 0.44f, 0.30f, 0.18f)

/**
 * Placeholder elegante para capas.
 *
 * Usado sempre que o arquivo não tem capa incorporada. A arte real é exibida
 * por [SongCover]; os dois compartilham a mesma forma e o mesmo encaixe.
 */
@Composable
fun CoverPlaceholder(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(24.dp),
    accent: Color = LeleuTheme.colors.accent,
    showWaveform: Boolean = true
) {
    val colors = LeleuTheme.colors
    val background = remember(colors) {
        Brush.linearGradient(
            colors = listOf(
                colors.surfaceElevated,
                colors.primaryBlue,
                colors.backgroundDeep
            )
        )
    }
    val borderBrush = remember(accent, colors) {
        Brush.linearGradient(
            colors = listOf(
                accent.copy(alpha = 0.55f),
                colors.primaryBlue.copy(alpha = 0.15f),
                colors.tertiary.copy(alpha = 0.28f)
            )
        )
    }

    Box(
        modifier = modifier
            .clip(shape)
            .background(background)
            .border(width = 1.dp, brush = borderBrush, shape = shape)
    ) {
        Box(
            Modifier
                .matchParentSize()
                .halftone(
                    color = accent,
                    dotSpacing = 24.dp,
                    dotRadius = 1.4.dp,
                    alpha = 0.10f,
                    startFraction = 0f,
                    endFraction = 0.6f
                )
        )

        Canvas(Modifier.fillMaxSize()) {
            val center = Offset(size.width * 0.78f, size.height * 0.84f)
            repeat(4) { index ->
                drawCircle(
                    color = accent.copy(alpha = 0.07f + index * 0.025f),
                    radius = size.minDimension * (0.16f + index * 0.11f),
                    center = center,
                    style = Stroke(width = 1.dp.toPx())
                )
            }

            drawLine(
                color = colors.tertiary.copy(alpha = 0.20f),
                start = Offset(size.width * 0.08f, size.height * 0.74f),
                end = Offset(size.width * 0.30f, size.height * 0.94f),
                strokeWidth = 1.5.dp.toPx()
            )

            if (showWaveform) {
                val barWidth = size.width * 0.045f
                val gap = size.width * 0.032f
                val totalWidth = barWidth * WaveformHeights.size + gap * (WaveformHeights.size - 1)
                var x = (size.width - totalWidth) / 2f

                for (index in WaveformHeights.indices) {
                    val height = size.height * WaveformHeights[index]
                    drawRoundRect(
                        color = if (index == 2) {
                            colors.tertiary.copy(alpha = 0.9f)
                        } else {
                            accent.copy(alpha = 0.85f)
                        },
                        topLeft = Offset(x, (size.height - height) / 2f),
                        size = Size(barWidth, height),
                        cornerRadius = CornerRadius(barWidth / 2f)
                    )
                    x += barWidth + gap
                }
            }
        }
    }
}
