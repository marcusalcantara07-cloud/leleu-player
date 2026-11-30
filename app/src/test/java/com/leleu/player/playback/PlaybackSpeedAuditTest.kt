package com.leleu.player.playback

import androidx.media3.common.C
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.AudioProcessor.AudioFormat
import androidx.media3.common.audio.SonicAudioProcessor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

/**
 * Auditoria de velocidade de reprodução e preservação de tonalidade.
 *
 * Testa:
 * 1. SonicAudioProcessor (motor de áudio do Media3/ExoPlayer):
 *    - Preservação da frequência (pitch) em 440 Hz para todas as velocidades
 *    - Relação entre tempo real e avanço do áudio (fator de escala de duração)
 * 2. PlaybackParameters e estabilidade do pitch em 1.0f
 * 3. ListeningProgress em todas as velocidades obrigatórias (0.50x a 2.00x)
 */
class PlaybackSpeedAuditTest {

    private val mandatorySpeeds = listOf(0.50f, 0.75f, 1.00f, 1.25f, 1.50f, 2.00f)

    @Test
    fun playbackParametersPreservaPitchEm1() {
        for (speed in mandatorySpeeds) {
            val params = PlaybackParameters(speed, 1.0f)
            assertEquals("Velocidade configurada incorreta", speed, params.speed, 0.001f)
            assertEquals("Pitch deve permanecer 1.0f", 1.0f, params.pitch, 0.001f)

            // Testar também o método withSpeed utilizado pelo MediaController
            val withSpeed = PlaybackParameters.DEFAULT.withSpeed(speed)
            assertEquals("withSpeed velocidade incorreta", speed, withSpeed.speed, 0.001f)
            assertEquals("withSpeed pitch deve ser 1.0f", 1.0f, withSpeed.pitch, 0.001f)
        }
    }

    @Test
    fun sonicAudioProcessorPreservaFrequenciaEEscalaDuracao() {
        val sampleRate = 44100
        val targetFreq = 440.0 // Lá 440 Hz
        val durationSeconds = 1.0
        val totalInputFrames = (sampleRate * durationSeconds).toInt()

        // Gera 1 segundo de senoide pura 440 Hz em PCM 16-bit estéreo
        val inputBuffer = ByteBuffer.allocate(totalInputFrames * 4).order(ByteOrder.LITTLE_ENDIAN)
        for (i in 0 until totalInputFrames) {
            val angle = 2.0 * PI * targetFreq * i / sampleRate
            val sampleVal = (sin(angle) * 30000).toInt().coerceIn(-32768, 32767).toShort()
            inputBuffer.putShort(sampleVal) // Canal esquerdo
            inputBuffer.putShort(sampleVal) // Canal direito
        }

        val inputFormat = AudioFormat(sampleRate, 2, C.ENCODING_PCM_16BIT)

        for (speed in mandatorySpeeds) {
            val sonic = SonicAudioProcessor()
            sonic.setSpeed(speed)
            sonic.setPitch(1.0f)

            val outputFormat = sonic.configure(inputFormat)
            sonic.flush(AudioProcessor.StreamMetadata.Builder().build())

            if (!sonic.isActive) {
                // Em 1.00x com pitch 1.0f, o SonicAudioProcessor fica inativo (bypass direto)
                // Isso economiza CPU e não processa o sinal desnecessariamente
                assertEquals(1.00f, speed, 0.001f)
                continue
            }

            assertEquals(sampleRate, outputFormat.sampleRate)
            assertEquals(2, outputFormat.channelCount)
            assertEquals(C.ENCODING_PCM_16BIT, outputFormat.encoding)

            // Processa o buffer
            inputBuffer.rewind()
            sonic.queueInput(inputBuffer)
            sonic.queueEndOfStream()

            val outputChunks = mutableListOf<ByteArray>()
            while (!sonic.isEnded) {
                val out = sonic.output
                if (out.hasRemaining()) {
                    val bytes = ByteArray(out.remaining())
                    out.get(bytes)
                    outputChunks.add(bytes)
                }
            }

            val totalOutputBytes = outputChunks.sumOf { it.size }
            val totalOutputFrames = totalOutputBytes / 4 // 2 canais * 2 bytes

            // A duração do áudio em segundos deve ser aproximadamente inputSeconds / speed
            val expectedFrames = (totalInputFrames / speed).toDouble()
            val tolerance = expectedFrames * 0.12 // 12% de tolerância para janelamento WSOLA
            assertTrue(
                "Para velocidade ${speed}x, esperado ~${expectedFrames.toInt()} frames, obtido $totalOutputFrames",
                abs(totalOutputFrames - expectedFrames) <= tolerance
            )

            // Análise de frequência do sinal de saída (estimativa por passagens por zero)
            if (totalOutputBytes > 0) {
                val fullBytes = ByteArray(totalOutputBytes)
                var writeOffset = 0
                for (chunk in outputChunks) {
                    System.arraycopy(chunk, 0, fullBytes, writeOffset, chunk.size)
                    writeOffset += chunk.size
                }
                val fullOut = ByteBuffer.wrap(fullBytes).order(ByteOrder.LITTLE_ENDIAN)

                // Montar array contíguo de amostras mono (canal esquerdo)
                val samples = ShortArray(totalOutputFrames)
                fullOut.rewind()
                var idx = 0
                while (fullOut.remaining() >= 4 && idx < totalOutputFrames) {
                    samples[idx++] = fullOut.short
                    fullOut.short // descarta direito
                }

                val detectedFreq = estimateFrequencyZeroCrossings(samples, sampleRate)
                // Se o pitch foi alterado com a velocidade (efeito chipmunk), freq seria 440 * speed
                // Ex: 2.0x -> 880 Hz; 0.5x -> 220 Hz.
                // Mas com preservação de tom, deve permanecer próximo de 440 Hz!
                assertTrue(
                    "Em velocidade ${speed}x, a frequência deveria permanecer ~440 Hz, mas foi $detectedFreq Hz",
                    abs(detectedFreq - targetFreq) < 25.0 // tolerância de 25 Hz para janelamento Sonic
                )
            }
        }
    }

    @Test
    fun avancoDaPosicaoEmRelacaoAoTempoReal() {
        // Valida que em cada velocidade o avanço da faixa por tempo real é:
        // deltaPosicao = deltaTempoReal * speed
        val wallDeltaMs = 1000L // 1 segundo real

        for (speed in mandatorySpeeds) {
            val expectedSongAdvanceMs = (wallDeltaMs * speed).toLong()

            // ListeningProgress deve aceitar esse avanço sem descartar como seek
            val progress = ListeningProgress(60_000L)
            progress.onTick(positionMs = 0L, wallDeltaMs = 0L, speed = speed)
            progress.onTick(
                positionMs = expectedSongAdvanceMs,
                wallDeltaMs = wallDeltaMs,
                speed = speed
            )

            assertEquals(
                "Em velocidade ${speed}x, avanço não foi registrado corretamente",
                expectedSongAdvanceMs,
                progress.listenedMs
            )
        }
    }

    @Test
    fun playbackSpeedsNormalizaCorretamente() {
        for (speed in mandatorySpeeds) {
            assertEquals(speed, PlaybackSpeeds.normalize(speed), 0.001f)
            assertTrue(PlaybackSpeeds.label(speed).endsWith("x"))
        }
        // Valores fora do padrão são aproximados para a velocidade mais próxima
        assertEquals(1.00f, PlaybackSpeeds.normalize(0.95f), 0.001f)
        assertEquals(1.25f, PlaybackSpeeds.normalize(1.20f), 0.001f)
        assertEquals(2.00f, PlaybackSpeeds.normalize(3.50f), 0.001f)
    }

    private fun estimateFrequencyZeroCrossings(samples: ShortArray, sampleRate: Int): Double {
        if (samples.size < 100) return 0.0
        var zeroCrossings = 0
        // Ignora transitório inicial do filtro (primeiros 500 samples)
        val start = (500).coerceAtMost(samples.size / 4)
        val end = (samples.size - 500).coerceAtLeast(start + 100)

        for (i in start until end - 1) {
            val s1 = samples[i]
            val s2 = samples[i + 1]
            if ((s1 <= 0 && s2 > 0) || (s1 >= 0 && s2 < 0)) {
                zeroCrossings++
            }
        }
        val analyzedDurationSec = (end - start).toDouble() / sampleRate
        // Cada ciclo completo possui 2 passagens por zero
        return (zeroCrossings / 2.0) / analyzedDurationSec
    }
}
