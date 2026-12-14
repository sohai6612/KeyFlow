package com.example.data

import com.example.data.model.NoteEvent
import com.example.data.model.SongTutorial
import com.example.data.model.TutorialDifficulty
import com.example.data.model.TutorialSection
import com.example.data.model.TutorialSource

object CuratedSongs {

    fun starterTutorials(userId: String): List<Pair<String, SongTutorial>> = listOf(
        "curated_fur_elise" to SongTutorial(
            userId = userId,
            title = "Fur Elise (Easy Motif)",
            artist = "Ludwig van Beethoven",
            sourceType = TutorialSource.CURATED.wireValue,
            difficulty = TutorialDifficulty.BEGINNER.wireValue,
            bpm = 74L,
            keySignature = "A Minor",
            timeSignature = "3/4",
            arrangementSummary = "Play the iconic opening melody with labeled keys and gentle finger numbers — no music reading background required.",
            artworkUrl = "",
            bestAccuracy = 0L,
            practiceCount = 0L,
            sections = listOf(
                TutorialSection(
                    title = "Iconic E5-D#5 Alternation",
                    measureRange = "Measures 1-4",
                    coachingTip = "Rest finger 5 on E5 and finger 4 on the black key D#5 so your hand barely moves.",
                    notes = listOf(
                        NoteEvent(76, "E5", 0.0, 0.5, "RH", 5, 1),
                        NoteEvent(75, "D#5", 0.5, 0.5, "RH", 4, 1),
                        NoteEvent(76, "E5", 1.0, 0.5, "RH", 5, 1),
                        NoteEvent(75, "D#5", 1.5, 0.5, "RH", 4, 1),
                        NoteEvent(76, "E5", 2.0, 0.5, "RH", 5, 1),
                        NoteEvent(71, "B4", 2.5, 0.5, "RH", 2, 1),
                        NoteEvent(74, "D5", 3.0, 0.5, "RH", 4, 2),
                        NoteEvent(72, "C5", 3.5, 0.5, "RH", 3, 2),
                        NoteEvent(69, "A4", 4.0, 1.5, "RH", 1, 2)
                    )
                ),
                TutorialSection(
                    title = "Gentle Arpeggio Answer",
                    measureRange = "Measures 5-8",
                    coachingTip = "Walk smoothly up C4-E4-A4 to land softly on B4 before repeating the motif.",
                    notes = listOf(
                        NoteEvent(60, "C4", 5.5, 0.5, "RH", 1, 3),
                        NoteEvent(64, "E4", 6.0, 0.5, "RH", 2, 3),
                        NoteEvent(69, "A4", 6.5, 0.5, "RH", 4, 3),
                        NoteEvent(71, "B4", 7.0, 1.5, "RH", 5, 3),
                        NoteEvent(64, "E4", 8.5, 0.5, "RH", 1, 4),
                        NoteEvent(68, "G#4", 9.0, 0.5, "RH", 2, 4),
                        NoteEvent(71, "B4", 9.5, 0.5, "RH", 4, 4),
                        NoteEvent(72, "C5", 10.0, 1.5, "RH", 5, 4)
                    )
                )
            )
        ),
        "curated_ode_to_joy" to SongTutorial(
            userId = userId,
            title = "Ode to Joy (First Song)",
            artist = "Ludwig van Beethoven",
            sourceType = TutorialSource.CURATED.wireValue,
            difficulty = TutorialDifficulty.BEGINNER.wireValue,
            bpm = 84L,
            keySignature = "C Major",
            timeSignature = "4/4",
            arrangementSummary = "Five white keys in one hand position — ideal for your very first 2 minutes at the piano.",
            artworkUrl = "",
            bestAccuracy = 0L,
            practiceCount = 0L,
            sections = listOf(
                TutorialSection(
                    title = "Five-Finger Position (C4-G4)",
                    measureRange = "Measures 1-4",
                    coachingTip = "Place thumb (1) on C4 and pinky (5) on G4. Every note stays right under your fingers.",
                    notes = listOf(
                        NoteEvent(64, "E4", 0.0, 1.0, "RH", 3, 1),
                        NoteEvent(64, "E4", 1.0, 1.0, "RH", 3, 1),
                        NoteEvent(65, "F4", 2.0, 1.0, "RH", 4, 1),
                        NoteEvent(67, "G4", 3.0, 1.0, "RH", 5, 1),
                        NoteEvent(67, "G4", 4.0, 1.0, "RH", 5, 2),
                        NoteEvent(65, "F4", 5.0, 1.0, "RH", 4, 2),
                        NoteEvent(64, "E4", 6.0, 1.0, "RH", 3, 2),
                        NoteEvent(62, "D4", 7.0, 1.0, "RH", 2, 2),
                        NoteEvent(60, "C4", 8.0, 1.0, "RH", 1, 3),
                        NoteEvent(60, "C4", 9.0, 1.0, "RH", 1, 3),
                        NoteEvent(62, "D4", 10.0, 1.0, "RH", 2, 3),
                        NoteEvent(64, "E4", 11.0, 1.0, "RH", 3, 3),
                        NoteEvent(64, "E4", 12.0, 1.5, "RH", 3, 4),
                        NoteEvent(62, "D4", 13.5, 0.5, "RH", 2, 4),
                        NoteEvent(62, "D4", 14.0, 2.0, "RH", 2, 4)
                    )
                )
            )
        ),
        "curated_clair_de_lune" to SongTutorial(
            userId = userId,
            title = "Clair de Lune (Dreamy Theme)",
            artist = "Claude Debussy",
            sourceType = TutorialSource.CURATED.wireValue,
            difficulty = TutorialDifficulty.EASY.wireValue,
            bpm = 62L,
            keySignature = "C Major (Transposed Easy)",
            timeSignature = "4/4",
            arrangementSummary = "Transposed into approachable white keys so beginners can feel Debussy's floating phrasing immediately.",
            artworkUrl = "",
            bestAccuracy = 0L,
            practiceCount = 0L,
            sections = listOf(
                TutorialSection(
                    title = "Moonlit Descending Sigh",
                    measureRange = "Measures 1-4",
                    coachingTip = "Let each long note ring gently; avoid rushing the descending step from G4 to E4.",
                    notes = listOf(
                        NoteEvent(67, "G4", 0.0, 1.5, "RH", 5, 1),
                        NoteEvent(64, "E4", 1.5, 1.5, "RH", 3, 1),
                        NoteEvent(65, "F4", 3.0, 0.5, "RH", 4, 1),
                        NoteEvent(64, "E4", 3.5, 0.5, "RH", 3, 1),
                        NoteEvent(62, "D4", 4.0, 2.0, "RH", 2, 2),
                        NoteEvent(64, "E4", 6.0, 1.0, "RH", 3, 2),
                        NoteEvent(62, "D4", 7.0, 0.5, "RH", 2, 2),
                        NoteEvent(60, "C4", 7.5, 0.5, "RH", 1, 2),
                        NoteEvent(62, "D4", 8.0, 2.0, "RH", 2, 3)
                    )
                )
            )
        ),
        "curated_canon_in_d" to SongTutorial(
            userId = userId,
            title = "Canon in D (Warm Melody)",
            artist = "Johann Pachelbel",
            sourceType = TutorialSource.CURATED.wireValue,
            difficulty = TutorialDifficulty.EASY.wireValue,
            bpm = 68L,
            keySignature = "D Major",
            timeSignature = "4/4",
            arrangementSummary = "Smooth descending melody introducing F#4 and C#4 black keys naturally in context.",
            artworkUrl = "",
            bestAccuracy = 0L,
            practiceCount = 0L,
            sections = listOf(
                TutorialSection(
                    title = "Sustained Opening Chorus",
                    measureRange = "Measures 1-4",
                    coachingTip = "Watch for F#4 and C#4 — the two black keys give this melody its warm shimmer.",
                    notes = listOf(
                        NoteEvent(66, "F#4", 0.0, 2.0, "RH", 4, 1),
                        NoteEvent(64, "E4", 2.0, 2.0, "RH", 3, 1),
                        NoteEvent(62, "D4", 4.0, 2.0, "RH", 2, 2),
                        NoteEvent(61, "C#4", 6.0, 2.0, "RH", 1, 2),
                        NoteEvent(59, "B3", 8.0, 2.0, "RH", 2, 3),
                        NoteEvent(57, "A3", 10.0, 2.0, "RH", 1, 3),
                        NoteEvent(59, "B3", 12.0, 2.0, "RH", 2, 4),
                        NoteEvent(61, "C#4", 14.0, 2.0, "RH", 3, 4)
                    )
                )
            )
        )
    )
}
