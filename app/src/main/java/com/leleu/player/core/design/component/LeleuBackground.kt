package com.leleu.player.core.design.component

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.leleu.player.core.design.modifier.halftone
import com.leleu.player.core.design.theme.LeleuTheme

/**
 * Fundo padrão do app: gradiente profundo, brilhos suaves e meio-tom.
 * Tudo estático — sem animação contínua para preservar bateria.
 */
@Composable
fun LeleuBackground(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    val colors = LeleuTheme.colors
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(colors.background, colors.backgroundDeep)
                )
            )
    ) {
        Canvas(Modifier.matchParentSize()) {
            val w = size.width
            val h = size.height

            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(colors.accent.copy(alpha = if (colors.isDark) 0.10f else 0.08f), Color.Transparent),
                    center = Offset(w * 0.92f, h * 0.02f),
                    radius = w * 0.78f
                ),
                radius = w * 0.78f,
                center = Offset(w * 0.92f, h * 0.02f)
            )

            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(colors.tertiary.copy(alpha = if (colors.isDark) 0.045f else 0.05f), Color.Transparent),
                    center = Offset(w * 0.04f, h * 0.94f),
                    radius = w * 0.65f
                ),
                radius = w * 0.65f,
                center = Offset(w * 0.04f, h * 0.94f)
            )

            val lineColor = colors.glowBlue.copy(alpha = if (colors.isDark) 0.03f else 0.04f)
            val step = 88.dp.toPx()
            var x = -h
            while (x < w) {
                drawLine(
                    color = lineColor,
                    start = Offset(x, 0f),
                    end = Offset(x + h * 0.5f, h),
                    strokeWidth = 1f
                )
                x += step
            }
        }

        Box(
            Modifier
                .matchParentSize()
                .halftone(
                    color = colors.glowBlue,
                    alpha = if (colors.isDark) 0.045f else 0.04f,
                    startFraction = 0f,
                    endFraction = 0.5f
                )
        )

        content()
    }
}
