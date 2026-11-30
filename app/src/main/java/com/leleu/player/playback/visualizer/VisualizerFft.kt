package com.leleu.player.playback.visualizer

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.ln
import kotlin.math.sin
import kotlin.math.sqrt

data class SpectrumData(
    val bands: FloatArray,
    val isBeat: Boolean = false
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (javaClass != other?.javaClass) return false
        other as SpectrumData
        return bands.contentEquals(other.bands) && isBeat == other.isBeat
    }

    override fun hashCode(): Int {
        var result = bands.contentHashCode()
        result = 31 * result + isBeat.hashCode()
        return result
    }
}

class VisualizerFft(
    val fftSize: Int = 1024,
    val barCount: Int = 28
) {
    init {
        require(fftSize > 0 && (fftSize and (fftSize - 1)) == 0) {
            "fftSize must be a power of 2: $fftSize"
        }
        require(barCount in 16..64) {
            "barCount must be between 16 and 64: $barCount"
        }
    }

    private val window = FloatArray(fftSize) { i ->
        (0.5f * (1f - cos(2.0 * PI * i / (fftSize - 1)))).toFloat()
    }

    private val real = FloatArray(fftSize)
    private val imag = FloatArray(fftSize)
    private val magnitudes = FloatArray(fftSize / 2)

    // Beat detection: moving average of bass energy over ~40 windows
    private val bassHistory = FloatArray(40)
    private var bassHistoryIdx = 0
    private var bassHistoryCount = 0

    fun fft(inputReal: FloatArray): FloatArray {
        val n = fftSize
        for (i in 0 until n) {
            real[i] = (if (i < inputReal.size) inputReal[i] else 0f) * window[i]
            imag[i] = 0f
        }

        var j = 0
        for (i in 0 until n - 1) {
            if (i < j) {
                val tempR = real[i]; real[i] = real[j]; real[j] = tempR
                val tempI = imag[i]; imag[i] = imag[j]; imag[j] = tempI
            }
            var k = n shr 1
            while (k <= j) {
                j -= k
                k = k shr 1
            }
            j += k
        }

        var len = 2
        while (len <= n) {
            val halfLen = len shr 1
            val angle = -2.0 * PI / len
            val wStepR = cos(angle).toFloat()
            val wStepI = sin(angle).toFloat()
            var i = 0
            while (i < n) {
                var wR = 1f
                var wI = 0f
                for (k in 0 until halfLen) {
                    val pos = i + k
                    val partner = pos + halfLen
                    val tr = real[partner] * wR - imag[partner] * wI
                    val ti = real[partner] * wI + imag[partner] * wR
                    real[partner] = real[pos] - tr
                    imag[partner] = imag[pos] - ti
                    real[pos] += tr
                    imag[pos] += ti
                    val nextWR = wR * wStepR - wI * wStepI
                    val nextWI = wR * wStepI + wI * wStepR
                    wR = nextWR
                    wI = nextWI
                }
                i += len
            }
            len = len shl 1
        }

        val halfN = n / 2
        val scale = 2f / n
        for (k in 0 until halfN) {
            val r = real[k]
            val im = imag[k]
            magnitudes[k] = sqrt(r * r + im * im) * scale
        }
        return magnitudes
    }

    fun computeBands(magnitudes: FloatArray, sampleRate: Int = 44100): SpectrumData {
        val bands = FloatArray(barCount)
        val halfN = fftSize / 2
        val binWidth = sampleRate.toFloat() / fftSize

        val minFreq = 35f
        val maxFreq = (sampleRate / 2f).coerceAtMost(16000f)
        val logRatio = ln(maxFreq / minFreq)

        var instantBassEnergy = 0f
        var bassBins = 0

        for (b in 0 until barCount) {
            val fStart = minFreq * Math.exp((b.toDouble() / barCount) * logRatio).toFloat()
            val fEnd = minFreq * Math.exp(((b + 1).toDouble() / barCount) * logRatio).toFloat()

            val binStart = (fStart / binWidth).toInt().coerceIn(1, halfN - 1)
            val binEnd = (fEnd / binWidth).toInt().coerceIn(binStart + 1, halfN)

            var sum = 0f
            var maxVal = 0f
            var count = 0
            for (bin in binStart until binEnd) {
                val mag = magnitudes[bin]
                sum += mag
                if (mag > maxVal) maxVal = mag
                count++

                val freq = bin * binWidth
                if (freq in 20f..160f) {
                    instantBassEnergy += mag * mag
                    bassBins++
                }
            }
            val avg = if (count > 0) sum / count else 0f
            val combined = 0.60f * avg + 0.40f * maxVal

            val bandProgress = b.toFloat() / (barCount - 1)
            val trebleBoost = 1.0f + 3.2f * bandProgress * bandProgress
            val weightedMag = combined * trebleBoost

            val compressed = ln(1f + weightedMag * 22f) / ln(1f + 22f)
            bands[b] = compressed.coerceIn(0.08f, 1f)
        }

        val avgBassEnergy = if (bassBins > 0) instantBassEnergy / bassBins else 0f
        bassHistory[bassHistoryIdx] = avgBassEnergy
        bassHistoryIdx = (bassHistoryIdx + 1) % bassHistory.size
        if (bassHistoryCount < bassHistory.size) bassHistoryCount++

        var historySum = 0f
        for (i in 0 until bassHistoryCount) {
            historySum += bassHistory[i]
        }
        val historyAverage = if (bassHistoryCount > 0) historySum / bassHistoryCount else 0f
        val isBeat = avgBassEnergy > 0.005f && avgBassEnergy > 1.4f * historyAverage

        return SpectrumData(bands = bands, isBeat = isBeat)
    }

    fun process(samples: FloatArray, sampleRate: Int = 44100): SpectrumData {
        val mags = fft(samples)
        return computeBands(mags, sampleRate)
    }

    fun smoothLevels(target: FloatArray, current: FloatArray): FloatArray {
        val out = FloatArray(barCount)
        for (i in 0 until barCount) {
            val t = if (i < target.size) target[i] else 0.08f
            val c = if (i < current.size) current[i] else 0.08f
            out[i] = if (t >= c) {
                (c * 0.15f + t * 0.85f).coerceIn(0.08f, 1f)
            } else {
                (c * 0.80f + t * 0.20f).coerceIn(0.08f, 1f)
            }
        }
        return out
    }
}
