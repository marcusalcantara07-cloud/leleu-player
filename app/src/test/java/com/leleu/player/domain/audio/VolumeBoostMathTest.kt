package com.leleu.player.domain.audio

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class VolumeBoostMathTest {

    @Test
    fun `percentToMillibels returns 0 for 100 percent`() {
        assertEquals(0, VolumeBoostMath.percentToMillibels(100))
    }

    @Test
    fun `percentToMillibels computes expected gains for presets`() {
        assertEquals(352, VolumeBoostMath.percentToMillibels(150))
        assertEquals(602, VolumeBoostMath.percentToMillibels(200))
        assertEquals(954, VolumeBoostMath.percentToMillibels(300))
    }

    @Test
    fun `percentToMillibels clamps values below 100 and above 300`() {
        assertEquals(0, VolumeBoostMath.percentToMillibels(0))
        assertEquals(0, VolumeBoostMath.percentToMillibels(50))
        assertEquals(0, VolumeBoostMath.percentToMillibels(-25))
        assertEquals(954, VolumeBoostMath.percentToMillibels(301))
        assertEquals(954, VolumeBoostMath.percentToMillibels(500))
    }

    @Test
    fun `clampPercent enforces 100 to 300 bounds`() {
        assertEquals(100, VolumeBoostMath.clampPercent(0))
        assertEquals(100, VolumeBoostMath.clampPercent(99))
        assertEquals(175, VolumeBoostMath.clampPercent(175))
        assertEquals(300, VolumeBoostMath.clampPercent(300))
        assertEquals(300, VolumeBoostMath.clampPercent(420))
    }

    @Test
    fun `stepUp and stepDown move by 10 and clamp at bounds`() {
        assertEquals(100, VolumeBoostMath.stepDown(100))
        assertEquals(100, VolumeBoostMath.stepDown(105))
        assertEquals(190, VolumeBoostMath.stepDown(200))
        assertEquals(210, VolumeBoostMath.stepUp(200))
        assertEquals(300, VolumeBoostMath.stepUp(295))
        assertEquals(300, VolumeBoostMath.stepUp(300))
    }

    @Test
    fun `shouldShowDistortionWarning is true only above 150 percent`() {
        assertFalse(VolumeBoostMath.shouldShowDistortionWarning(100))
        assertFalse(VolumeBoostMath.shouldShowDistortionWarning(150))
        assertTrue(VolumeBoostMath.shouldShowDistortionWarning(151))
        assertTrue(VolumeBoostMath.shouldShowDistortionWarning(200))
        assertTrue(VolumeBoostMath.shouldShowDistortionWarning(300))
    }
}
