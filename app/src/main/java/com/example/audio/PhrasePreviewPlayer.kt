package com.example.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import com.example.data.model.MidiNoteUtils
import com.example.data.model.NoteEvent
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

/**
 * Synthesizes warm acoustic-like piano tones via AudioTrack so learners can preview
 * how any phrase or song section sounds before playing on their own piano.
 */
class PhrasePreviewPlayer(
    private val sampleRate: Int = 22050
) {
    suspend fun playPhrase(
        notes: List<NoteEvent>,
        bpm: Int,
        onBeatProgress: (Double) -> Unit,
        onComplete: () -> Unit
    ) = withContext(Dispatchers.Default) {
        if (notes.isEmpty()) {
            onComplete()
            return@withContext
        }

        val sorted = notes.sortedBy { it.startBeat }
        val baseBeat = sorted.first().startBeat
        val secondsPerBeat = 60.0 / bpm.coerceIn(30, 240)
        val totalBeats = sorted.maxOf { (it.startBeat - baseBeat) + it.durationBeats } + 0.5
        val totalSamples = (totalBeats * secondsPerBeat * sampleRate).toInt().coerceAtLeast(sampleRate)

        val mixBuffer = DoubleArray(totalSamples)
        for (note in sorted) {
            val startSec = (note.startBeat - baseBeat) * secondsPerBeat
            val durSec = (note.durationBeats * secondsPerBeat).coerceIn(0.18, 3.0)
            val startSample = (startSec * sampleRate).toInt().coerceIn(0, totalSamples - 1)
            val noteSamples = (durSec * sampleRate).toInt().coerceAtLeast(1)
            val freq = MidiNoteUtils.midiToFrequency(note.midiNote.toInt())

            for (i in 0 until noteSamples) {
                val idx = startSample + i
                if (idx >= totalSamples) break
                val t = i.toDouble() / sampleRate
                val attack = (i / (sampleRate * 0.012)).coerceAtMost(1.0)
                val decay = exp(-3.4 * (t / durSec))
                val tone = 0.65 * sin(2.0 * PI * freq * t) +
                    0.25 * sin(2.0 * PI * freq * 2.0 * t) * exp(-2.5 * t) +
                    0.10 * sin(2.0 * PI * freq * 3.0 * t) * exp(-4.0 * t)
                mixBuffer[idx] += tone * attack * decay * 0.45
            }
        }

        val pcm = ShortArray(totalSamples) { i ->
            (mixBuffer[i].coerceIn(-0.95, 0.95) * Short.MAX_VALUE).toInt().toShort()
        }

        val minBuf = AudioTrack.getMinBufferSize(
            sampleRate,
            AudioFormat.CHANNEL_OUT_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        ).coerceAtLeast(4096)

        val track = AudioTrack.Builder()
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                    .build()
            )
            .setAudioFormat(
                AudioFormat.Builder()
                    .setSampleRate(sampleRate)
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                    .build()
            )
            .setBufferSizeInBytes(minBuf)
            .setTransferMode(AudioTrack.MODE_STREAM)
            .build()

        try {
            track.play()
            val chunkSize = 1024
            var offset = 0
            while (offset < pcm.size && currentCoroutineContext().isActive) {
                val len = minOf(chunkSize, pcm.size - offset)
                track.write(pcm, offset, len)
                offset += len
                val beat = baseBeat + (offset.toDouble() / sampleRate) / secondsPerBeat
                onBeatProgress(beat)
            }
        } finally {
            try {
                track.stop()
            } catch (_: Exception) {
            }
            try {
                track.release()
            } catch (_: Exception) {
            }
            onComplete()
        }
    }
}
