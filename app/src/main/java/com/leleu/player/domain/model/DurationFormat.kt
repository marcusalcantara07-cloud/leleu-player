package com.leleu.player.domain.model

/**
 * Formatação de duração sem `String.format` (evita alocação e custo de locale
 * a cada item de lista).
 */
object DurationFormat {

    fun label(durationMs: Long): String {
        val totalSeconds = (durationMs / 1000L).coerceAtLeast(0L)
        val hours = totalSeconds / 3600L
        val minutes = (totalSeconds % 3600L) / 60L
        val seconds = totalSeconds % 60L

        return if (hours > 0L) {
            buildString {
                append(hours)
                append(':')
                append(pad2(minutes))
                append(':')
                append(pad2(seconds))
            }
        } else {
            buildString {
                append(minutes)
                append(':')
                append(pad2(seconds))
            }
        }
    }

    private fun pad2(value: Long): String = if (value < 10L) "0$value" else value.toString()
}
