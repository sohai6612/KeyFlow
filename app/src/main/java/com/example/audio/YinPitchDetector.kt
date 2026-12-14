package com.example.audio

import com.example.data.model.MidiNoteUtils
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.sqrt

data class PitchReading(
    val frequencyHz: Double,
    val midiNote: Int,
    val noteLabel: String,
    val centsOffset: Int,
    val confidence: Float,
    val volumeDb: Float
)

/**
 * Pure Kotlin YIN pitch detector tuned for acoustic and digital piano microphones (C2 to C7).
 */
class YinPitchDetector(
    private val sampleRate: Int = 44100,
    private val threshold: Float = 0.16f,
    private val minFreqHz: Double = 60.0,
    private val maxFreqHz: Double = 2100.0
) {
    fun analyze(samples: ShortArray, count: Int): PitchReading? {
        if (count < 1024) return null

        var sumSquares = 0.0
        for (i in 0 until count) {
            val norm = samples[i] / 32768.0
            sumSquares += norm * norm
        }
        val rms = sqrt(sumSquares / count)
        val volumeDb = (20.0 * log10(max(rms, 1e-6))).toFloat()

        // Noise floor gate: ignore room silence or faint background rustle
        if (rms < 0.010) {
            return null
        }

        val halfSize = count / 2
        val maxLag = minOf(halfSize - 1, (sampleRate / minFreqHz).toInt())
        val minLag = maxOf(2, (sampleRate / maxFreqHz).toInt())
        if (maxLag <= minLag + 2) return null

        val floatSamples = FloatArray(count) { idx -> samples[idx] / 32768f }
        val yinBuffer = FloatArray(maxLag + 1)

        // Step 1: Difference function
        for (tau in 1..maxLag) {
            var sum = 0f
            for (i in 0 until halfSize) {
                val delta = floatSamples[i] - floatSamples[i + tau]
                sum += delta * delta
            }
            yinBuffer[tau] = sum
        }

        // Step 2: Cumulative mean normalized difference function (CMNDF)
        yinBuffer[0] = 1f
        var runningSum = 0f
        for (tau in 1..maxLag) {
            runningSum += yinBuffer[tau]
            yinBuffer[tau] = if (runningSum > 0f) {
                yinBuffer[tau] * tau / runningSum
            } else {
                1f
            }
        }

        // Step 3: Absolute threshold
        var tauEstimate = -1
        var tau = minLag
        while (tau < maxLag) {
            if (yinBuffer[tau] < threshold) {
                while (tau + 1 <= maxLag && yinBuffer[tau + 1] < yinBuffer[tau]) {
                    tau++
                }
                tauEstimate = tau
                break
            }
            tau++
        }

        if (tauEstimate == -1) {
            // Fallback to global minimum inside search bounds if mildly harmonic
            var bestTau = minLag
            var bestVal = Float.MAX_VALUE
            for (t in minLag..maxLag) {
                if (yinBuffer[t] < bestVal) {
                    bestVal = yinBuffer[t]
                    bestTau = t
                }
            }
            if (bestVal > 0.28f) return null
            tauEstimate = bestTau
        }

        // Step 4: Parabolic interpolation for sub-sample precision
        val betterTau = if (tauEstimate in 1 until maxLag) {
            val s0 = yinBuffer[tauEstimate - 1]
            val s1 = yinBuffer[tauEstimate]
            val s2 = yinBuffer[tauEstimate + 1]
            val denom = 2f * (2f * s1 - s2 - s0)
            if (kotlin.math.abs(denom) > 1e-6f) {
                tauEstimate + (s2 - s0) / denom
            } else {
                tauEstimate.toFloat()
            }
        } else {
            tauEstimate.toFloat()
        }

        if (betterTau <= 0f) return null
        val freqHz = sampleRate.toDouble() / betterTau
        if (freqHz < minFreqHz || freqHz > maxFreqHz) return null

        val confidence = (1f - yinBuffer[tauEstimate]).coerceIn(0f, 1f)
        if (confidence < 0.65f) return null

        val (midi, cents) = MidiNoteUtils.frequencyToMidiAndCents(freqHz)
        return PitchReading(
            frequencyHz = freqHz,
            midiNote = midi,
            noteLabel = MidiNoteUtils.midiToLabel(midi),
            centsOffset = cents,
            confidence = confidence,
            volumeDb = volumeDb
        )
    }

    fun measureDb(samples: ShortArray, count: Int): Float {
        if (count <= 0) return -60f
        var sumSquares = 0.0
        for (i in 0 until count) {
            val norm = samples[i] / 32768.0
            sumSquares += norm * norm
        }
        val rms = sqrt(sumSquares / count)
        return (20.0 * log10(max(rms, 1e-5))).toFloat().coerceIn(-60f, 0f)
    }
}
