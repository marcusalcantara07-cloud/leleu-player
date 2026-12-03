package com.leleu.player.domain.audio

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class VolumeKeyControllerTest {

    private fun state(
        volume: Int = 7,
        max: Int = 15,
        boost: Int = 100
    ) = VolumeKeyState(systemVolume = volume, systemMaxVolume = max, boostPercent = boost)

    @Test
    fun `increase raises system volume while below max`() {
        val transition = VolumeKeyController.increase(state(volume = 5, max = 15))

        assertEquals(6, transition.state.systemVolume)
        assertEquals(6, transition.systemVolume)
        assertEquals(100, transition.boostPercent)
        assertEquals(100, transition.state.boostPercent)
    }

    @Test
    fun `increase never touches boost before system reaches 100 percent`() {
        // Penúltimo passo: sistema vai a 100% e o boost continua intacto.
        val transition = VolumeKeyController.increase(state(volume = 14, max = 15, boost = 150))

        assertEquals(15, transition.state.systemVolume)
        assertEquals(150, transition.state.boostPercent)
        assertEquals(15, transition.systemVolume)
    }

    @Test
    fun `increase at system max raises boost`() {
        val transition = VolumeKeyController.increase(state(volume = 15, max = 15, boost = 100))

        assertEquals(110, transition.boostPercent)
        assertEquals(110, transition.state.boostPercent)
        assertNull(transition.systemVolume)
        assertEquals(15, transition.state.systemVolume)
    }

    @Test
    fun `increase stops at boost max`() {
        val transition = VolumeKeyController.increase(state(volume = 15, max = 15, boost = 300))

        assertEquals(300, transition.boostPercent)
        assertEquals(300, transition.state.boostPercent)
        assertNull(transition.systemVolume)
        assertFalse(transition.state.canIncrease)
    }

    @Test
    fun `decrease lowers boost before system volume`() {
        val transition = VolumeKeyController.decrease(state(volume = 15, max = 15, boost = 200))

        assertEquals(190, transition.boostPercent)
        assertEquals(190, transition.state.boostPercent)
        assertNull(transition.systemVolume)
        assertEquals(15, transition.state.systemVolume)
    }

    @Test
    fun `decrease falls through to system volume when boost is at 100 percent`() {
        val transition = VolumeKeyController.decrease(state(volume = 10, max = 15, boost = 100))

        assertEquals(9, transition.state.systemVolume)
        assertEquals(9, transition.systemVolume)
        assertEquals(100, transition.boostPercent)
    }

    @Test
    fun `decrease from 110 percent boost returns to 100 without changing system`() {
        val transition = VolumeKeyController.decrease(state(volume = 15, max = 15, boost = 110))

        assertEquals(100, transition.boostPercent)
        assertNull(transition.systemVolume)
        assertEquals(15, transition.state.systemVolume)
    }

    @Test
    fun `decrease at zero system volume with min boost is a no-op`() {
        val transition = VolumeKeyController.decrease(state(volume = 0, max = 15, boost = 100))

        assertEquals(0, transition.state.systemVolume)
        assertEquals(0, transition.systemVolume)
        assertEquals(100, transition.boostPercent)
        assertFalse(transition.state.canDecrease)
    }

    @Test
    fun `full upward sweep from empty to boost max passes through every system step first`() {
        var current = state(volume = 0, max = 15, boost = 100)
        val systemSteps = mutableListOf<Int>()

        repeat(15) {
            val transition = VolumeKeyController.increase(current)
            transition.systemVolume?.let { systemSteps.add(it) }
            current = transition.state
        }

        assertEquals((1..15).toList(), systemSteps)
        assertEquals(15, current.systemVolume)
        assertEquals(100, current.boostPercent)
        assertTrue(current.isSystemAtMax)

        val firstBoostStep = VolumeKeyController.increase(current)
        assertEquals(110, firstBoostStep.boostPercent)
        assertNull(firstBoostStep.systemVolume)
    }

    @Test
    fun `full downward sweep lowers boost to min then drains system volume`() {
        var current = state(volume = 15, max = 15, boost = 300)
        val systemSteps = mutableListOf<Int>()

        repeat(45) {
            val transition = VolumeKeyController.decrease(current)
            transition.systemVolume?.takeIf { it != current.systemVolume }?.let { systemSteps.add(it) }
            current = transition.state
        }

        assertEquals(100, current.boostPercent)
        assertEquals((14 downTo 0).toList(), systemSteps)
    }

    @Test
    fun `system percent is derived from index and max`() {
        assertEquals(0, state(volume = 0, max = 15).systemPercent)
        assertEquals(100, state(volume = 15, max = 15).systemPercent)
        assertEquals(67, state(volume = 10, max = 15).systemPercent)
        assertEquals(0, VolumeKeyState(systemVolume = 3, systemMaxVolume = 0, boostPercent = 100).systemPercent)
    }

    @Test
    fun `fill fraction merges system and boost ranges`() {
        assertEquals(0f, state(volume = 0, max = 10, boost = 100).fillFraction, 0.0001f)
        assertEquals(0.5f, state(volume = 10, max = 10, boost = 100).fillFraction, 0.0001f)
        assertEquals(1f, state(volume = 10, max = 10, boost = 300).fillFraction, 0.0001f)
        assertEquals(0.25f, state(volume = 5, max = 10, boost = 100).fillFraction, 0.0001f)
    }

    @Test
    fun `withBoost clamps and keeps system volume untouched`() {
        val transition = VolumeKeyController.withBoost(state(volume = 12, max = 15), 420)

        assertEquals(300, transition.boostPercent)
        assertNull(transition.systemVolume)
        assertEquals(12, transition.state.systemVolume)
    }

    @Test
    fun `increase without a system range only moves the boost`() {
        val transition = VolumeKeyController.increase(
            VolumeKeyState(systemVolume = 0, systemMaxVolume = 0, boostPercent = 100)
        )

        assertEquals(110, transition.boostPercent)
        assertNull(transition.systemVolume)
    }

    @Test
    fun `status label shows system volume and boost`() {
        assertEquals("Volume 85% • Boost 150%", VolumeStatusFormat.label(85, 150))
        assertEquals("Volume 100% • Boost 100%", VolumeStatusFormat.label(100, 100))
        assertEquals("Volume 0% • Boost 300%", VolumeStatusFormat.label(-4, 900))
    }
}
