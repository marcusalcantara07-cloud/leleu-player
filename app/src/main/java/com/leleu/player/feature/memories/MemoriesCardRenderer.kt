package com.leleu.player.feature.memories

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.text.TextPaint
import android.text.TextUtils
import androidx.core.content.FileProvider
import com.leleu.player.domain.recap.MusicRecap
import java.io.File
import java.io.FileOutputStream
import java.text.NumberFormat
import java.util.Locale

/**
 * Renderiza o card final de Memórias 2026 em Bitmap (Canvas -> PNG) e compartilha via ACTION_SEND.
 */
object MemoriesCardRenderer {

    private const val CARD_WIDTH = 1080
    private const val CARD_HEIGHT = 1920

    fun renderBitmap(recap: MusicRecap, year: Int = 2026): Bitmap {
        val bitmap = Bitmap.createBitmap(CARD_WIDTH, CARD_HEIGHT, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        val tealBg = Color.parseColor("#32B78C")
        val darkInk = Color.parseColor("#0D1114")
        val mutedInk = Color.parseColor("#1B4D3E")
        val creamPanel = Color.parseColor("#F5F2E7")
        val bluePanel = Color.parseColor("#1E88E5")
        val redHighlight = Color.parseColor("#D93829")
        val dividerColor = Color.argb(40, 13, 17, 20)

        canvas.drawColor(tealBg)

        val numberFmt = NumberFormat.getIntegerInstance(Locale("pt", "BR"))
        val leftMargin = 64f
        val rightMargin = CARD_WIDTH - 64f
        val contentWidth = rightMargin - leftMargin

        // Cabeçalho da marca
        val brandPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = darkInk
            textSize = 40f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        canvas.drawCircle(leftMargin + 22f, 118f, 22f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#1E88E5")
        })
        canvas.drawCircle(leftMargin + 22f, 118f, 8f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = creamPanel
        })
        canvas.drawText("Leleu Player", leftMargin + 60f, 132f, brandPaint)

        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = darkInk
            textSize = 86f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        canvas.drawText("Memórias $year", leftMargin, 250f, titlePaint)

        // Moldura de filme com os 2 números principais
        val filmTop = 340f
        val filmHeight = 400f
        val filmRect = RectF(leftMargin - 8f, filmTop, rightMargin + 8f, filmTop + filmHeight)
        val filmPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = darkInk }
        canvas.save()
        canvas.rotate(-1.2f, CARD_WIDTH / 2f, filmTop + filmHeight / 2f)
        canvas.drawRect(filmRect, filmPaint)

        // Perfurações da película de filme (topo e base)
        val holePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = tealBg }
        val holeW = 16f
        val holeH = 12f
        var hx = filmRect.left + 14f
        while (hx + holeW < filmRect.right - 8f) {
            canvas.drawRoundRect(
                RectF(hx, filmRect.top + 10f, hx + holeW, filmRect.top + 10f + holeH),
                2f, 2f, holePaint
            )
            canvas.drawRoundRect(
                RectF(hx, filmRect.bottom - 10f - holeH, hx + holeW, filmRect.bottom - 10f),
                2f, 2f, holePaint
            )
            hx += 32f
        }

        val innerTop = filmRect.top + 32f
        val innerBottom = filmRect.bottom - 32f
        val gap = 14f
        val halfW = (filmRect.width() - 36f - gap) / 2f
        val leftPanel = RectF(filmRect.left + 18f, innerTop, filmRect.left + 18f + halfW, innerBottom)
        val rightPanel = RectF(leftPanel.right + gap, innerTop, filmRect.right - 18f, innerBottom)

        canvas.drawRect(leftPanel, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = creamPanel })
        canvas.drawRect(rightPanel, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = bluePanel })

        val panelLabelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = darkInk
            textSize = 24f
            letterSpacing = 0.08f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        }
        canvas.drawText("MINUTOS TOTAIS", leftPanel.left + 28f, leftPanel.top + 56f, panelLabelPaint)
        canvas.drawText("MÚSICAS TOCADAS", rightPanel.left + 28f, rightPanel.top + 56f, panelLabelPaint)

        val bigNumberPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = darkInk
            textSize = 110f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val minutesText = numberFmt.format(recap.totalMinutesListened)
        val tracksText = numberFmt.format(recap.totalTracksPlayed)

        // Ajusta fonte se o número for muito grande
        while (bigNumberPaint.measureText(minutesText) > leftPanel.width() - 48f && bigNumberPaint.textSize > 56f) {
            bigNumberPaint.textSize -= 4f
        }
        val numY = leftPanel.bottom - 64f
        canvas.drawText(minutesText, leftPanel.left + 28f, numY, bigNumberPaint)

        // Destaque oval vermelho em torno de Minutos Totais
        val ovalPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = redHighlight
            style = Paint.Style.STROKE
            strokeWidth = 7f
        }
        val ovalRect = RectF(
            leftPanel.left + 14f,
            numY - bigNumberPaint.textSize * 0.92f,
            leftPanel.left + 44f + bigNumberPaint.measureText(minutesText),
            numY + 24f
        )
        canvas.drawOval(ovalRect, ovalPaint)

        val tracksNumberPaint = Paint(bigNumberPaint).apply { textSize = 110f }
        while (tracksNumberPaint.measureText(tracksText) > rightPanel.width() - 48f && tracksNumberPaint.textSize > 56f) {
            tracksNumberPaint.textSize -= 4f
        }
        canvas.drawText(tracksText, rightPanel.left + 28f, numY, tracksNumberPaint)
        canvas.restore()

        // Listas Top 5 Artistas e Top 5 Músicas
        val sectionHeaderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = mutedInk
            textSize = 26f
            letterSpacing = 0.10f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        }
        val rankPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = 36f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val itemPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = darkInk
            textSize = 36f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = dividerColor
            strokeWidth = 2f
        }

        var cursorY = 850f
        canvas.drawText("TOP ARTISTAS", leftMargin, cursorY, sectionHeaderPaint)
        cursorY += 54f
        val artists = recap.topArtists.take(5)
        if (artists.isEmpty()) {
            canvas.drawText("Sem dados suficientes", leftMargin, cursorY, itemPaint)
            cursorY += 64f
        } else {
            artists.forEachIndexed { idx, item ->
                rankPaint.color = if (idx == 0) redHighlight else mutedInk
                canvas.drawText("${idx + 1}", leftMargin, cursorY, rankPaint)
                val ellipsized = TextUtils.ellipsize(
                    item.artist,
                    itemPaint,
                    contentWidth - 52f,
                    TextUtils.TruncateAt.END
                ).toString()
                canvas.drawText(ellipsized, leftMargin + 48f, cursorY, itemPaint)
                canvas.drawLine(leftMargin, cursorY + 18f, rightMargin, cursorY + 18f, linePaint)
                cursorY += 64f
            }
        }

        cursorY += 50f
        canvas.drawText("TOP MÚSICAS", leftMargin, cursorY, sectionHeaderPaint)
        cursorY += 54f
        val songs = recap.topSongs.take(5)
        if (songs.isEmpty()) {
            canvas.drawText("Sem dados suficientes", leftMargin, cursorY, itemPaint)
        } else {
            songs.forEachIndexed { idx, item ->
                rankPaint.color = if (idx == 0) redHighlight else mutedInk
                canvas.drawText("${idx + 1}", leftMargin, cursorY, rankPaint)
                val ellipsized = TextUtils.ellipsize(
                    item.title,
                    itemPaint,
                    contentWidth - 52f,
                    TextUtils.TruncateAt.END
                ).toString()
                canvas.drawText(ellipsized, leftMargin + 48f, cursorY, itemPaint)
                canvas.drawLine(leftMargin, cursorY + 18f, rightMargin, cursorY + 18f, linePaint)
                cursorY += 64f
            }
        }

        // Rodapé "LELEU PLAYER"
        val footerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = darkInk
            textSize = 26f
            letterSpacing = 0.14f
            textAlign = Paint.Align.RIGHT
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        }
        canvas.drawText("LELEU PLAYER", rightMargin, CARD_HEIGHT - 84f, footerPaint)

        return bitmap
    }

    fun saveAndShare(context: Context, recap: MusicRecap, year: Int = 2026) {
        val bitmap = renderBitmap(recap, year)
        val dir = File(context.cacheDir, "memories").apply { mkdirs() }
        val file = File(dir, "leleu_memorias_$year.png")
        FileOutputStream(file).use { out ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
        }
        bitmap.recycle()

        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "image/png"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_TEXT, "Minhas Memórias $year no Leleu Player!")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(
            Intent.createChooser(shareIntent, "Compartilhar Memórias $year")
        )
    }
}
