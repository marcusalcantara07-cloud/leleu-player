package com.leleu.player.playback.visualizer

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.sin

class VisualizerFftTest {

    private val fft = VisualizerFft(fftSize = 1024, barCount = 28)

    @Test
    fun silencioGeraNiveisNoChaoDeRepouso() {
        val silence = FloatArray(1024)
        val spectrum = fft.process(silence)

        assertEquals(28, spectrum.bands.size)
        assertFalse(spectrum.isBeat)

        // Todos os níveis em silêncio devem repousar no piso mínimo (0.08f)
        for (b in spectrum.bands) {
            assertEquals(0.08f, b, 0.01f)
        }
    }

    @Test
    fun ondaSenoidalGeraEnergiaNaBandaCorrespondente() {
        val sampleRate = 44100
        val targetFreq = 440.0 // Lá 4 (A4) ~ 440Hz
        val sineWave = FloatArray(1024) { i ->
            (sin(2.0 * PI * targetFreq * i / sampleRate) * 0.9f).toFloat()
        }

        val spectrum = fft.process(sineWave, sampleRate)
        assertEquals(28, spectrum.bands.size)

        // Em 440Hz (faixa de médios), deve haver um pico claro bem acima do repouso
        val maxBand = spectrum.bands.maxOrNull() ?: 0f
        assertTrue("O pico deve ser significativo: $maxBand", maxBand > 0.40f)

        // As bandas muito altas (acima de 10kHz) não devem ter energia dominante
        val highFreqBand = spectrum.bands.last()
        assertTrue("Altas frequências devem estar perto do piso: $highFreqBand", highFreqBand < maxBand * 0.5f)
    }

    @Test
    fun suavizacaoAplicaAtaqueRapidoEDecaySuave() {
        val current = FloatArray(28) { 0.10f }
        val targetHigh = FloatArray(28) { 0.90f }

        // Ataque: deve subir rapidamente em direção ao alvo
        val attacked = fft.smoothLevels(target = targetHigh, current = current)
        for (i in 0 until 28) {
            assertTrue("Ataque deve subir fortemente: ${attacked[i]}", attacked[i] > 0.70f)
        }

        // Decay: deve cair suavemente sem zerar abruptamente
        val targetLow = FloatArray(28) { 0.08f }
        val decayed = fft.smoothLevels(target = targetLow, current = attacked)
        for (i in 0 until 28) {
            assertTrue("Decay deve descer com suavidade: ${decayed[i]}", decayed[i] in 0.50f..0.85f)
        }
    }

    @Test
    fun escalaLogaritmicaMantemNiveisNormalizadosEntreMinEMax() {
        // Sinal composto com grave, médio e agudo com alta amplitude
        val sampleRate = 44100
        val mixedSignal = FloatArray(1024) { i ->
            val b = sin(2.0 * PI * 60.0 * i / sampleRate)
            val m = sin(2.0 * PI * 1000.0 * i / sampleRate)
            val t = sin(2.0 * PI * 8000.0 * i / sampleRate)
            ((b + m + t) / 3.0f).toFloat()
        }

        val spectrum = fft.process(mixedSignal, sampleRate)
        for (i in 0 until 28) {
            val level = spectrum.bands[i]
            assertTrue("Nível deve estar entre 0.08 e 1.0: $level", level in 0.08f..1.0f)
        }
    }
}
