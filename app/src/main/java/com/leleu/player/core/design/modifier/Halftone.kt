package com.leleu.player.core.design.modifier

import android.graphics.Paint
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.leleu.player.core.design.theme.LeleuGlowBlue

/**
 * Textura de meio-tom (halftone).
 *
 * Os pontos são calculados uma única vez por tamanho (drawWithCache) e
 * desenhados em uma só chamada ao canvas nativo. A versão anterior fazia um
 * `drawCircle` por ponto, o que custava centenas de comandos de desenho por
 * quadro no fundo da tela.
 */
fun Modifier.halftone(
    color: Color = LeleuGlowBlue,
    dotSpacing: Dp = 20.dp,
    dotRadius: Dp = 1.15.dp,
    alpha: Float = 0.05f,
    startFraction: Float = 0f,
    endFraction: Float = 1f
): Modifier = drawWithCache {
    val spacing = dotSpacing.toPx()
    val radius = dotRadius.toPx()
    val top = size.height * startFraction
    val bottom = size.height * endFraction

    val columns = ((size.width / spacing).toInt() + 2).coerceAtLeast(1)
    val rows = (((bottom - top) / spacing).toInt() + 2).coerceAtLeast(1)

    val points = FloatArray(columns * rows * 2)
    var index = 0
    var row = 0
    var y = top
    while (y <= bottom) {
        var col = 0
        var x = if (row % 2 == 0) 0f else spacing / 2f
        while (x <= size.width) {
            if ((row + col) % 3 != 0) {
                points[index++] = x
                points[index++] = y
            }
            x += spacing
            col++
        }
        y += spacing
        row++
    }

    val dotPoints = if (index == points.size) points else points.copyOf(index)

    val paint = Paint().apply {
        isAntiAlias = true
        style = Paint.Style.FILL
        strokeCap = Paint.Cap.ROUND
        strokeWidth = radius * 2f
        this.color = color.copy(alpha = color.alpha * alpha).toArgb()
    }

    onDrawBehind {
        if (dotPoints.isNotEmpty()) {
            drawIntoCanvas { canvas ->
                canvas.nativeCanvas.drawPoints(dotPoints, paint)
            }
        }
    }
}
