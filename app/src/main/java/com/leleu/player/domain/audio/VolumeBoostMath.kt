package com.leleu.player.domain.audio

import kotlin.math.log10
import kotlin.math.roundToInt

/**
 * Cálculos puros de ganho (mB) e limites do amplificador de volume (100%–300%).
 */
object VolumeBoostMath {
    const val MIN_PERCENT = 100
    const val MAX_PERCENT = 300
    const val DEFAULT_PERCENT = 100
    const val STEP_PERCENT = 10
    const val DISTORTION_WARNING_THRESHOLD_PERCENT = 150

    val PRESETS = listOf(100, 150, 200, 300)

    fun clampPercent(percent: Int): Int = percent.coerceIn(MIN_PERCENT, MAX_PERCENT)

    /**
     * Converte o percentual [100..300] para ganho em millibels (mB):
     * gain_mB = round(20 * log10(percent / 100.0) * 100).
     * 100% = 0 mB (desligado), 300% ≈ 954 mB.
     */
    fun percentToMillibels(percent: Int): Int {
        val clamped = clampPercent(percent)
        if (clamped <= MIN_PERCENT) return 0
        val ratio = clamped / 100.0
        return (2000.0 * log10(ratio)).roundToInt()
    }

    fun stepDown(percent: Int): Int = clampPercent(percent - STEP_PERCENT)

    fun stepUp(percent: Int): Int = clampPercent(percent + STEP_PERCENT)

    fun shouldShowDistortionWarning(percent: Int): Boolean =
        clampPercent(percent) > DISTORTION_WARNING_THRESHOLD_PERCENT
}
