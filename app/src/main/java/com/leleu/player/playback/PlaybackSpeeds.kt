package com.leleu.player.playback

import java.util.Locale
import kotlin.math.abs

/**
 * Velocidades oferecidas pelo acelerador.
 *
 * O ExoPlayer usa o processador Sonic, que estica o tempo sem mudar o tom:
 * a tonalidade original é preservada em todas as opções.
 */
object PlaybackSpeeds {
    val ALL: List<Float> = listOf(0.50f, 0.75f, 1.00f, 1.25f, 1.50f, 1.75f, 2.00f)
    const val DEFAULT: Float = 1.00f

    fun normalize(value: Float): Float =
        ALL.minByOrNull { abs(it - value) } ?: DEFAULT

    fun label(speed: Float): String =
        String.format(Locale.getDefault(), "%.2f", normalize(speed)) + "x"
}
