package com.example.audio

import android.annotation.SuppressLint
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.isActive

private const val TAG = "PianoMicListener"

sealed interface MicAudioEvent {
    data class SignalLevel(val volumeDb: Float) : MicAudioEvent
    data class StablePitch(val reading: PitchReading, val isNewOnset: Boolean) : MicAudioEvent
    data class Error(val message: String) : MicAudioEvent
}

class PianoMicrophoneListener(
    private val sampleRate: Int = 44100,
    private val frameSize: Int = 2048
) {
    private val detector = YinPitchDetector(sampleRate = sampleRate)

    @SuppressLint("MissingPermission")
    fun listen(): Flow<MicAudioEvent> = flow {
        val minBufferBytes = AudioRecord.getMinBufferSize(
            sampleRate,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        )
        if (minBufferBytes == AudioRecord.ERROR || minBufferBytes == AudioRecord.ERROR_BAD_VALUE) {
            emit(MicAudioEvent.Error("Microphone hardware configuration is unsupported on this device."))
            return@flow
        }

        val bufferSizeBytes = maxOf(minBufferBytes, frameSize * 4)
        var audioRecord: AudioRecord? = null

        try {
            audioRecord = AudioRecord(
                MediaRecorder.AudioSource.MIC,
                sampleRate,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT,
                bufferSizeBytes
            )

            if (audioRecord.state != AudioRecord.STATE_INITIALIZED) {
                emit(MicAudioEvent.Error("Could not initialize microphone recorder."))
                return@flow
            }

            audioRecord.startRecording()
            val ringBuffer = ShortArray(frameSize)
            val hopSize = 1024
            val readChunk = ShortArray(hopSize)

            // Prime first half
            var filled = 0
            var lastMidi: Int? = null
            var consecutiveSame = 0
            var silentFrames = 0
            var lastEmittedOnsetMidi: Int? = null
            var lastOnsetTimeMs = 0L

            while (currentCoroutineContext().isActive) {
                val readCount = audioRecord.read(readChunk, 0, hopSize)
                if (readCount < 0) {
                    Log.w(TAG, "AudioRecord read returned $readCount")
                    continue
                }
                if (readCount == 0) continue

                if (filled + readCount <= frameSize) {
                    System.arraycopy(readChunk, 0, ringBuffer, filled, readCount)
                    filled += readCount
                } else {
                    // Slide window by readCount
                    val keep = frameSize - readCount
                    System.arraycopy(ringBuffer, readCount, ringBuffer, 0, keep)
                    System.arraycopy(readChunk, 0, ringBuffer, keep, readCount)
                    filled = frameSize
                }

                if (filled < frameSize) continue

                val db = detector.measureDb(ringBuffer, frameSize)
                emit(MicAudioEvent.SignalLevel(db))

                val reading = detector.analyze(ringBuffer, frameSize)
                if (reading == null) {
                    silentFrames++
                    if (silentFrames >= 4) {
                        lastMidi = null
                        consecutiveSame = 0
                        lastEmittedOnsetMidi = null
                    }
                    continue
                }

                silentFrames = 0
                if (reading.midiNote == lastMidi) {
                    consecutiveSame++
                } else {
                    lastMidi = reading.midiNote
                    consecutiveSame = 1
                }

                // Require 2 consistent frames (~46ms) to reject transient key-click noise
                if (consecutiveSame >= 2) {
                    val now = System.currentTimeMillis()
                    val isNewOnset = (lastEmittedOnsetMidi != reading.midiNote) ||
                        (now - lastOnsetTimeMs > 650L && consecutiveSame == 2)
                    if (isNewOnset) {
                        lastEmittedOnsetMidi = reading.midiNote
                        lastOnsetTimeMs = now
                    }
                    emit(MicAudioEvent.StablePitch(reading = reading, isNewOnset = isNewOnset))
                }
            }
        } catch (se: SecurityException) {
            Log.e(TAG, "Microphone permission denied", se)
            emit(MicAudioEvent.Error("Microphone permission is required to listen to your piano."))
        } catch (e: Exception) {
            Log.e(TAG, "Microphone capture failed", e)
            emit(MicAudioEvent.Error(e.localizedMessage ?: "Audio capture error"))
        } finally {
            try {
                if (audioRecord?.recordingState == AudioRecord.RECORDSTATE_RECORDING) {
                    audioRecord.stop()
                }
            } catch (_: Exception) {
            }
            try {
                audioRecord?.release()
            } catch (_: Exception) {
            }
        }
    }.flowOn(Dispatchers.Default)
}
