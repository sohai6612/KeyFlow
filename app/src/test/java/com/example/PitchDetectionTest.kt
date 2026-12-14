package com.example

import com.example.audio.YinPitchDetector
import com.example.data.model.MidiNoteUtils
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

class PitchDetectionTest {

    private fun synthesizeTone(freqHz: Double, sampleRate: Int = 44100, count: Int = 2048): ShortArray {
        return ShortArray(count) { i ->
            val t = i.toDouble() / sampleRate
            val sample = 0.7 * sin(2.0 * PI * freqHz * t) +
                0.2 * sin(2.0 * PI * freqHz * 2.0 * t)
            (sample * 24000.0).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
        }
    }

    @Test
    fun yinDetectsPianoNotesAccurately() {
        val detector = YinPitchDetector(sampleRate = 44100)

        val c4Samples = synthesizeTone(261.63)
        val c4Reading = detector.analyze(c4Samples, c4Samples.size)
        assertNotNull(c4Reading)
        assertEquals(60, c4Reading!!.midiNote)
        assertEquals("C4", c4Reading.noteLabel)
        assertTrue(abs(c4Reading.centsOffset) <= 15)

        val fSharp4Samples = synthesizeTone(369.99)
        val fSharp4Reading = detector.analyze(fSharp4Samples, fSharp4Samples.size)
        assertNotNull(fSharp4Reading)
        assertEquals(66, fSharp4Reading!!.midiNote)
        assertEquals("F#4", fSharp4Reading.noteLabel)

        val a4Samples = synthesizeTone(440.0)
        val a4Reading = detector.analyze(a4Samples, a4Samples.size)
        assertNotNull(a4Reading)
        assertEquals(69, a4Reading!!.midiNote)
        assertEquals("A4", a4Reading.noteLabel)
    }

    @Test
    fun correctionHintGivesClearKeyGuidance() {
        val hint = MidiNoteUtils.buildCorrectionHint(playedMidi = 65, targetMidi = 66)
        assertTrue(hint.contains("F4"))
        assertTrue(hint.contains("F#4"))
        assertTrue(hint.contains("right"))
        assertTrue(hint.contains("black key"))
    }
}
