package com.example

import com.example.data.model.MidiNoteUtils
import com.example.data.model.SongTutorial
import com.example.data.model.TutorialDifficulty
import com.example.ui.components.keyboardMidiRange
import com.example.ui.screens.filterSongTutorials
import org.junit.Assert.assertEquals
import org.junit.Test

class StudioFeatureTest {

    private val sampleTutorials = listOf(
        SongTutorial(
            id = "1",
            title = "Fur Elise",
            artist = "Ludwig van Beethoven",
            difficulty = TutorialDifficulty.EASY.wireValue
        ),
        SongTutorial(
            id = "2",
            title = "Ode to Joy",
            artist = "Ludwig van Beethoven",
            difficulty = TutorialDifficulty.BEGINNER.wireValue
        ),
        SongTutorial(
            id = "3",
            title = "Clair de Lune",
            artist = "Claude Debussy",
            difficulty = TutorialDifficulty.INTERMEDIATE.wireValue
        )
    )

    @Test
    fun libraryFilterMatchesTitleComposerAndDifficulty() {
        assertEquals(
            listOf("1"),
            filterSongTutorials(sampleTutorials, "fur elise", null).map { it.id }
        )
        assertEquals(
            listOf("1", "2"),
            filterSongTutorials(sampleTutorials, "Beethoven", null).map { it.id }
        )
        assertEquals(
            listOf("2"),
            filterSongTutorials(sampleTutorials, "Zero-Basics", null).map { it.id }
        )
        assertEquals(
            listOf("3"),
            filterSongTutorials(sampleTutorials, "intermediate", null).map { it.id }
        )
        assertEquals(
            listOf("1"),
            filterSongTutorials(sampleTutorials, "Beethoven", TutorialDifficulty.EASY).map { it.id }
        )
    }

    @Test
    fun fullKeyboardCoversAll88Keys() {
        val fullRange = keyboardMidiRange(showFullKeyboard = true)
        assertEquals(21, fullRange.first)
        assertEquals(108, fullRange.last)
        assertEquals(88, fullRange.count())
        assertEquals(52, fullRange.count { !MidiNoteUtils.isBlackKey(it) })
        assertEquals(36, fullRange.count { MidiNoteUtils.isBlackKey(it) })
        assertEquals("A0", MidiNoteUtils.midiToLabel(fullRange.first))
        assertEquals("C8", MidiNoteUtils.midiToLabel(fullRange.last))

        val focusedRange = keyboardMidiRange(showFullKeyboard = false)
        assertEquals(48, focusedRange.first)
        assertEquals(84, focusedRange.last)
    }
}
