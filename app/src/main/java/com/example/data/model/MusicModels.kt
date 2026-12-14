package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import kotlin.math.abs
import kotlin.math.ln
import kotlin.math.pow
import kotlin.math.roundToInt

enum class TutorialSource(val wireValue: String) {
    CURATED("CURATED"),
    CUSTOM_AI("CUSTOM_AI");

    companion object {
        fun fromWire(raw: String): TutorialSource =
            entries.firstOrNull { it.wireValue == raw } ?: CUSTOM_AI
    }
}

enum class TutorialDifficulty(val wireValue: String, val label: String) {
    BEGINNER("BEGINNER", "Zero-Basics"),
    EASY("EASY", "Easy"),
    INTERMEDIATE("INTERMEDIATE", "Intermediate");

    companion object {
        fun fromWire(raw: String): TutorialDifficulty =
            entries.firstOrNull { it.wireValue == raw } ?: BEGINNER
    }
}

enum class PracticeMode(val wireValue: String, val label: String) {
    WAIT_FOR_NOTE("WAIT_FOR_NOTE", "Wait for Note"),
    TEMPO_FLOW("TEMPO_FLOW", "Tempo Flow");

    companion object {
        fun fromWire(raw: String): PracticeMode =
            entries.firstOrNull { it.wireValue == raw } ?: WAIT_FOR_NOTE
    }
}

@Keep
@IgnoreExtraProperties
data class NoteEvent(
    val midiNote: Long = 60L,
    val noteLabel: String = "C4",
    val startBeat: Double = 0.0,
    val durationBeats: Double = 1.0,
    val hand: String = "RH",
    val finger: Long = 1L,
    val measure: Long = 1L
)

@Keep
@IgnoreExtraProperties
data class TutorialSection(
    val title: String = "",
    val measureRange: String = "",
    val coachingTip: String = "",
    val notes: List<NoteEvent> = emptyList()
)

@Keep
@IgnoreExtraProperties
data class SongTutorial(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val artist: String = "",
    val sourceType: String = TutorialSource.CUSTOM_AI.wireValue,
    val difficulty: String = TutorialDifficulty.BEGINNER.wireValue,
    val bpm: Long = 76L,
    val keySignature: String = "C Major",
    val timeSignature: String = "4/4",
    val arrangementSummary: String = "",
    val artworkUrl: String = "",
    val bestAccuracy: Long = 0L,
    val practiceCount: Long = 0L,
    val sections: List<TutorialSection> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun totalNotesCount(): Int = sections.sumOf { it.notes.size }
}

@Keep
@IgnoreExtraProperties
data class PracticeSession(
    @DocumentId val id: String = "",
    val userId: String = "",
    val tutorialId: String = "",
    val songTitle: String = "",
    val practiceMode: String = PracticeMode.WAIT_FOR_NOTE.wireValue,
    val accuracyPercent: Long = 0L,
    val bestStreak: Long = 0L,
    val notesHit: Long = 0L,
    val notesTotal: Long = 1L,
    val missedNotesSummary: String = "",
    val aiCoachTips: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

data class OnlineSongCandidate(
    val trackId: String,
    val title: String,
    val artist: String,
    val album: String,
    val genre: String,
    val artworkUrl: String
)

object MidiNoteUtils {
    private val NOTE_NAMES = arrayOf("C", "C#", "D", "D#", "E", "F", "F#", "G", "G#", "A", "A#", "B")
    private val DIATONIC_STEP_IN_OCTAVE = intArrayOf(0, 0, 1, 1, 2, 3, 3, 4, 4, 5, 5, 6)
    private val IS_SHARP = booleanArrayOf(false, true, false, true, false, false, true, false, true, false, true, false)

    fun midiToLabel(midi: Int): String {
        val clamped = midi.coerceIn(21, 108)
        val name = NOTE_NAMES[clamped % 12]
        val octave = (clamped / 12) - 1
        return "$name$octave"
    }

    fun labelToMidi(label: String): Int? {
        val trimmed = label.trim().uppercase()
        val match = Regex("^([A-G])(#|B)?(\\d)$").matchEntire(trimmed) ?: return null
        val letter = match.groupValues[1]
        val accidental = match.groupValues[2]
        val octave = match.groupValues[3].toIntOrNull() ?: return null
        val base = when (letter) {
            "C" -> 0
            "D" -> 2
            "E" -> 4
            "F" -> 5
            "G" -> 7
            "A" -> 9
            "B" -> 11
            else -> return null
        }
        val offset = when (accidental) {
            "#" -> 1
            "B" -> -1
            else -> 0
        }
        return ((octave + 1) * 12 + base + offset).coerceIn(21, 108)
    }

    fun midiToFrequency(midi: Int): Double =
        440.0 * 2.0.pow((midi - 69) / 12.0)

    fun frequencyToMidiAndCents(freqHz: Double): Pair<Int, Int> {
        val exactMidi = 69.0 + 12.0 * (ln(freqHz / 440.0) / ln(2.0))
        val nearestMidi = exactMidi.roundToInt().coerceIn(21, 108)
        val cents = ((exactMidi - nearestMidi) * 100.0).roundToInt().coerceIn(-50, 50)
        return nearestMidi to cents
    }

    fun isBlackKey(midi: Int): Boolean = IS_SHARP[(midi % 12 + 12) % 12]

    fun hasSharp(midi: Int): Boolean = IS_SHARP[(midi % 12 + 12) % 12]

    /**
     * Returns diatonic staff step relative to C4 (Middle C = 0, D4 = 1, E4 = 2, ..., B3 = -1).
     */
    fun diatonicStepFromC4(midi: Int): Int {
        val octave = (midi / 12) - 1
        val semitone = (midi % 12 + 12) % 12
        return (octave - 4) * 7 + DIATONIC_STEP_IN_OCTAVE[semitone]
    }

    /**
     * Generates a plain-English directional hint when the learner hits a different key on their piano.
     */
    fun buildCorrectionHint(playedMidi: Int, targetMidi: Int): String {
        val playedLabel = midiToLabel(playedMidi)
        val targetLabel = midiToLabel(targetMidi)
        val diff = targetMidi - playedMidi
        if (diff == 0) return "Spot on — $targetLabel"
        if (abs(diff) == 12) {
            val dir = if (diff > 0) "one octave higher" else "one octave lower"
            return "Heard $playedLabel — play $targetLabel ($dir)"
        }
        val direction = if (diff > 0) "right (higher)" else "left (lower)"
        val steps = abs(diff)
        val keyWord = if (steps == 1) "key" else "keys"
        val sharpHint = if (isBlackKey(targetMidi)) " (black key)" else ""
        return "Heard $playedLabel — move $steps $keyWord $direction to $targetLabel$sharpHint"
    }
}
