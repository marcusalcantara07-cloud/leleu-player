package com.leleu.player.playback.visualizer

import java.nio.ByteBuffer
import java.nio.ByteOrder

object AudioVisualizerBridge {
    const val BUFFER_SIZE = 1024

    @Volatile
    var isEnabled: Boolean = false

    @Volatile
    var isPlaying: Boolean = false

    @Volatile
    var isUiActive: Boolean = false

    fun shouldCapture(): Boolean = isEnabled && isPlaying && isUiActive

    private val lock = Any()
    private val ringBuffer = FloatArray(BUFFER_SIZE)
    private var writePos = 0

    fun feedPcm(bytes: ByteArray, sampleRate: Int, channelCount: Int) {
        if (!shouldCapture()) return
        val channels = channelCount.coerceAtLeast(1)
        val shortBuffer = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN).asShortBuffer()
        val totalShorts = shortBuffer.remaining()
        if (totalShorts <= 0) return

        val frames = totalShorts / channels
        if (frames <= 0) return

        synchronized(lock) {
            for (f in 0 until frames) {
                var sum = 0
                for (c in 0 until channels) {
                    sum += shortBuffer.get()
                }
                val mono = sum / channels
                ringBuffer[writePos] = (mono / 32768.0f).coerceIn(-1f, 1f)
                writePos = (writePos + 1) % BUFFER_SIZE
            }
        }
    }

    fun readLatestSamples(dest: FloatArray): Boolean {
        synchronized(lock) {
            val destLen = dest.size.coerceAtMost(BUFFER_SIZE)
            var readIndex = (writePos - destLen + BUFFER_SIZE) % BUFFER_SIZE
            for (i in 0 until destLen) {
                dest[i] = ringBuffer[readIndex]
                readIndex = (readIndex + 1) % BUFFER_SIZE
            }
        }
        return isPlaying && shouldCapture()
    }

    fun clear() {
        synchronized(lock) {
            ringBuffer.fill(0f)
            writePos = 0
        }
    }
}
