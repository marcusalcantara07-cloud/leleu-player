package com.leleu.player.playback.visualizer

import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.BaseAudioProcessor
import androidx.media3.common.util.UnstableApi
import java.nio.ByteBuffer

/**
 * Intercepta os frames PCM 16-bit diretamente no pipeline do ExoPlayer antes de
 * chegar ao AudioTrack/AudioSink, garantindo sinal de áudio 100% confiável e
 * sem necessidade de RECORD_AUDIO ou dependência de HAL/OEM (como MIUI/HyperOS).
 */
@OptIn(UnstableApi::class)
class VisualizerAudioProcessor : BaseAudioProcessor() {

    override fun onConfigure(inputAudioFormat: AudioProcessor.AudioFormat): AudioProcessor.AudioFormat {
        return inputAudioFormat
    }

    override fun queueInput(inputBuffer: ByteBuffer) {
        val remaining = inputBuffer.remaining()
        if (remaining <= 0) return

        if (outputAudioFormat.encoding != C.ENCODING_PCM_FLOAT && AudioVisualizerBridge.shouldCapture()) {
            val position = inputBuffer.position()
            val bytes = ByteArray(remaining)
            inputBuffer.get(bytes)
            inputBuffer.position(position)
            AudioVisualizerBridge.feedPcm(bytes, outputAudioFormat.sampleRate, outputAudioFormat.channelCount)
        }

        val buffer = replaceOutputBuffer(remaining)
        buffer.put(inputBuffer)
        buffer.flip()
    }
}
