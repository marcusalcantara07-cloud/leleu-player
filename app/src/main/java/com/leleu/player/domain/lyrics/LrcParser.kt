package com.leleu.player.domain.lyrics

import androidx.compose.runtime.Immutable

@Immutable
data class LyricLine(
    val timestampMs: Long,
    val text: String
)

/**
 * Parser de letras sincronizadas no formato LRC (`[mm:ss.xx] Texto`).
 * Suporta múltiplos timestamps na mesma linha, milissegundos de 2 ou 3 dígitos
 * e ignora tags de metadados (`[ar:]`, `[ti:]`, etc.) ou linhas inválidas.
 */
object LrcParser {

    private val TIMESTAMP_REGEX = Regex("""\[(\d{1,3}):(\d{2})(?:[.:](\d{1,3}))?]""")

    fun parse(raw: String): List<LyricLine> {
        if (raw.isBlank()) return emptyList()

        val result = ArrayList<LyricLine>()
        raw.lineSequence().forEach { line ->
            val trimmed = line.trim()
            if (trimmed.isEmpty()) return@forEach

            val matches = TIMESTAMP_REGEX.findAll(trimmed).toList()
            if (matches.isEmpty()) return@forEach

            // O texto da letra começa após o último timestamp da linha.
            val lastMatchEnd = matches.last().range.last + 1
            val text = trimmed.substring(lastMatchEnd).trim()
            if (text.isEmpty()) return@forEach

            for (match in matches) {
                val timestampMs = parseTimestamp(match) ?: continue
                result.add(LyricLine(timestampMs = timestampMs, text = text))
            }
        }

        result.sortBy { it.timestampMs }
        return result
    }

    /**
     * Retorna o índice da linha ativa para [positionMs], ou -1 se ainda não
     * chegou na primeira linha ou a lista estiver vazia.
     */
    fun activeLineIndex(lines: List<LyricLine>, positionMs: Long): Int {
        if (lines.isEmpty() || positionMs < lines[0].timestampMs) return -1
        var low = 0
        var high = lines.lastIndex
        var ans = 0
        while (low <= high) {
            val mid = (low + high) ushr 1
            if (lines[mid].timestampMs <= positionMs) {
                ans = mid
                low = mid + 1
            } else {
                high = mid - 1
            }
        }
        return ans
    }

    private fun parseTimestamp(match: MatchResult): Long? {
        val minutes = match.groupValues[1].toLongOrNull() ?: return null
        val seconds = match.groupValues[2].toLongOrNull() ?: return null
        if (seconds >= 60L) return null

        val fractionRaw = match.groupValues[3]
        val millis = when (fractionRaw.length) {
            0 -> 0L
            1 -> (fractionRaw.toLongOrNull() ?: return null) * 100L
            2 -> (fractionRaw.toLongOrNull() ?: return null) * 10L
            else -> fractionRaw.substring(0, 3).toLongOrNull() ?: return null
        }
        return minutes * 60_000L + seconds * 1_000L + millis
    }
}
