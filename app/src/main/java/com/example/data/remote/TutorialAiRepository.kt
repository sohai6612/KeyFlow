package com.example.data.remote

import android.util.Log
import com.example.data.model.MidiNoteUtils
import com.example.data.model.NoteEvent
import com.example.data.model.SongTutorial
import com.example.data.model.TutorialDifficulty
import com.example.data.model.TutorialSection
import com.example.data.model.TutorialSource
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.GenerationConfig
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

private const val TAG = "TutorialAiRepo"
private const val PRIMARY_MODEL = "gemini-4-hydrogen"
private const val FALLBACK_MODEL = "gemini-3.5-flash-lite"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
)

class TutorialAiRepository {

    private val tutorialSchema: Schema = Schema.obj(
        properties = mapOf(
            "bpm" to Schema.integer("Suggested beginner practice tempo between 55 and 130 BPM"),
            "keySignature" to Schema.string("Approachable musical key such as C Major, G Major, or A Minor"),
            "timeSignature" to Schema.string("Time signature such as 4/4 or 3/4"),
            "arrangementSummary" to Schema.string("One concise friendly sentence describing how this arrangement helps a beginner play the song immediately"),
            "sections" to Schema.array(
                description = "2 to 4 playable song sections in chronological order",
                items = Schema.obj(
                    properties = mapOf(
                        "title" to Schema.string("Short section name like Intro Hook or Chorus Melody"),
                        "measureRange" to Schema.string("Measure span like Measures 1-4"),
                        "coachingTip" to Schema.string("Practical hand position or fingering tip for this section"),
                        "notes" to Schema.array(
                            description = "8 to 20 sequential melodic piano notes for this section",
                            items = Schema.obj(
                                properties = mapOf(
                                    "midiNote" to Schema.integer("MIDI note number between 48 (C3) and 84 (C6)"),
                                    "durationBeats" to Schema.double("Duration in beats such as 0.5, 1.0, 1.5, or 2.0"),
                                    "hand" to Schema.enumeration(listOf("RH", "LH"), "Right hand RH or Left hand LH"),
                                    "finger" to Schema.integer("Suggested finger number from 1 (thumb) to 5 (pinky)")
                                )
                            )
                        )
                    )
                )
            )
        )
    )

    private val coachTipsSchema: Schema = Schema.obj(
        properties = mapOf(
            "tips" to Schema.array(
                description = "Exactly 3 short, specific, encouraging piano coaching tips based on the learner's missed notes",
                items = Schema.string("Actionable piano tip under 140 characters")
            )
        )
    )

    private val tutorialSystemInstruction = content {
        text(
            """
            You are an expert piano teacher arranging recognizable, rewarding beginner-friendly piano tutorials.
            Arrange the requested song into playable sections whose notes reflect its signature melodic contour, rhythm, and mood.
            Guidelines:
            - Keep MIDI notes in a comfortable acoustic piano range (48..84, mainly 60..79 for melody).
            - For BEGINNER difficulty, favor white-key-friendly transpositions (C Major / A Minor / G Major) and single-hand RH melody.
            - For EASY or INTERMEDIATE, include memorable left-hand anchor bass notes (LH) alternating cleanly with RH melody (do not stack simultaneous notes at the exact same beat so microphone pitch detection tracks cleanly).
            - Assign realistic finger numbers 1..5 that minimize awkward jumps.
            """.trimIndent()
        )
    }

    private fun buildTutorialConfig(level: ThinkingLevel): GenerationConfig = generationConfig {
        responseMimeType = "application/json"
        responseSchema = tutorialSchema
        maxOutputTokens = 8192
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private fun buildCoachConfig(level: ThinkingLevel): GenerationConfig = generationConfig {
        responseMimeType = "application/json"
        responseSchema = coachTipsSchema
        maxOutputTokens = 2048
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private val primaryTutorialModel by lazy {
        Firebase.ai.generativeModel(
            modelName = PRIMARY_MODEL,
            generationConfig = buildTutorialConfig(ThinkingLevel.LOW),
            systemInstruction = tutorialSystemInstruction
        )
    }

    private val fallbackTutorialModel by lazy {
        Firebase.ai.generativeModel(
            modelName = FALLBACK_MODEL,
            generationConfig = buildTutorialConfig(ThinkingLevel.MINIMAL),
            systemInstruction = tutorialSystemInstruction
        )
    }

    private val primaryCoachModel by lazy {
        Firebase.ai.generativeModel(
            modelName = PRIMARY_MODEL,
            generationConfig = buildCoachConfig(ThinkingLevel.LOW)
        )
    }

    private val fallbackCoachModel by lazy {
        Firebase.ai.generativeModel(
            modelName = FALLBACK_MODEL,
            generationConfig = buildCoachConfig(ThinkingLevel.MINIMAL)
        )
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out; failing over to $FALLBACK_MODEL", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) throw e
            Log.w(TAG, "Primary model hit transient error; failing over to $FALLBACK_MODEL", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    suspend fun generateSongTutorial(
        userId: String,
        songTitle: String,
        artist: String,
        genre: String,
        artworkUrl: String,
        difficulty: TutorialDifficulty,
        onStageProgress: (String) -> Unit
    ): Result<SongTutorial> {
        val prompt = """
            Create a playable piano tutorial arrangement for:
            Song: "$songTitle"
            Artist: "$artist"
            Genre/Style: "${genre.ifBlank { "Contemporary" }}"
            Learner Level: ${difficulty.label} (${difficulty.wireValue})

            Include 3 distinct sections (e.g., Intro Hook, Verse Motif, Chorus Melody) with 10 to 16 sequential notes per section so the learner can master the recognizable tune section by section.
        """.trimIndent()

        return try {
            onStageProgress("Listening to song structure & choosing key...")
            val rawJson = runWithFallback(primaryTutorialModel, fallbackTutorialModel) { model ->
                val buffer = StringBuilder()
                var notifiedSections = false
                model.generateContentStream(prompt).collect { chunk ->
                    val delta = chunk.text
                    if (!delta.isNullOrEmpty()) {
                        buffer.append(delta)
                        if (!notifiedSections && buffer.length > 260) {
                            notifiedSections = true
                            onStageProgress("Arranging labeled notes & fingerings...")
                        }
                    }
                }
                buffer.toString()
            }

            if (rawJson.isBlank()) {
                return Result.failure(IllegalStateException("AI arrangement returned an empty response."))
            }

            onStageProgress("Polishing measures & coaching tips...")
            val tutorial = parseTutorialJson(
                jsonString = rawJson,
                userId = userId,
                songTitle = songTitle,
                artist = artist,
                artworkUrl = artworkUrl,
                difficulty = difficulty
            )
            Result.success(tutorial)
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Tutorial generation timed out", e)
            Result.failure(Exception("Tutorial generation timed out. Please try again."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Tutorial generation failed", e)
            Result.failure(Exception(e.localizedMessage ?: "Failed to generate tutorial."))
        }
    }

    suspend fun generateCoachTips(
        songTitle: String,
        difficulty: TutorialDifficulty,
        accuracyPercent: Int,
        bestStreak: Int,
        missedNotesSummary: String
    ): Result<List<String>> {
        val prompt = """
            You are an encouraging, practical piano coach helping a self-taught learner who plays by reading labeled notes and falling bars.
            Song: "$songTitle" (${difficulty.label})
            Session Accuracy: $accuracyPercent%
            Best Streak: $bestStreak notes
            Missed / Hesitated Notes: ${missedNotesSummary.ifBlank { "None — clean run!" }}

            Provide 3 concrete, encouraging practice tips specifically addressing those missed notes, hand shifts, or rhythm habits.
        """.trimIndent()

        return try {
            val rawJson = runWithFallback(primaryCoachModel, fallbackCoachModel) { model ->
                val buffer = StringBuilder()
                model.generateContentStream(prompt).collect { chunk ->
                    val delta = chunk.text
                    if (!delta.isNullOrEmpty()) {
                        buffer.append(delta)
                    }
                }
                buffer.toString()
            }

            if (rawJson.isBlank()) {
                return Result.failure(IllegalStateException("Coach returned an empty response."))
            }

            val json = JSONObject(rawJson)
            val tipsArray = json.optJSONArray("tips")
            val tips = buildList {
                if (tipsArray != null) {
                    for (i in 0 until tipsArray.length()) {
                        val tip = tipsArray.optString(i).trim()
                        if (tip.isNotEmpty()) add(tip.take(260))
                    }
                }
            }.take(5)

            if (tips.isEmpty()) {
                Result.failure(IllegalStateException("Coach returned no tips."))
            } else {
                Result.success(tips)
            }
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Coach tip generation timed out", e)
            Result.failure(Exception("Coach timed out. Please retry."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Coach tip generation failed", e)
            Result.failure(Exception(e.localizedMessage ?: "Failed to fetch AI coaching tips."))
        }
    }

    private fun parseTutorialJson(
        jsonString: String,
        userId: String,
        songTitle: String,
        artist: String,
        artworkUrl: String,
        difficulty: TutorialDifficulty
    ): SongTutorial {
        val root = JSONObject(jsonString)
        val bpm = root.optLong("bpm", 78L).coerceIn(45L, 180L)
        val keySig = root.optString("keySignature", "C Major").trim().ifBlank { "C Major" }.take(32)
        val timeSig = root.optString("timeSignature", "4/4").trim().ifBlank { "4/4" }.take(16)
        val summary = root.optString("arrangementSummary", "")
            .trim()
            .ifBlank { "Custom ${difficulty.label.lowercase()} piano arrangement for $songTitle." }
            .take(500)

        val beatsPerMeasure = timeSig.substringBefore("/").toIntOrNull()?.coerceIn(2, 6) ?: 4
        val sectionsJson = root.optJSONArray("sections")
            ?: throw IllegalStateException("Tutorial JSON missing sections.")

        var runningBeat = 0.0
        val parsedSections = mutableListOf<TutorialSection>()
        for (sIdx in 0 until minOf(sectionsJson.length(), 10)) {
            val secObj = sectionsJson.optJSONObject(sIdx) ?: continue
            val secTitle = secObj.optString("title", "Section ${sIdx + 1}").trim().take(100)
            val secTip = secObj.optString("coachingTip", "Relax your wrist and follow the amber guide.")
                .trim().take(260)
            val notesJson = secObj.optJSONArray("notes") ?: continue

            val sectionNotes = mutableListOf<NoteEvent>()
            val firstMeasure = (runningBeat / beatsPerMeasure).toLong() + 1L
            for (nIdx in 0 until notesJson.length()) {
                val nObj = notesJson.optJSONObject(nIdx) ?: continue
                val midi = nObj.optInt("midiNote", 60).coerceIn(36, 96)
                val duration = nObj.optDouble("durationBeats", 1.0).coerceIn(0.25, 4.0)
                val hand = if (nObj.optString("hand", "RH").uppercase() == "LH") "LH" else "RH"
                val finger = nObj.optLong("finger", 1L).coerceIn(1L, 5L)
                val measure = (runningBeat / beatsPerMeasure).toLong() + 1L

                sectionNotes.add(
                    NoteEvent(
                        midiNote = midi.toLong(),
                        noteLabel = MidiNoteUtils.midiToLabel(midi),
                        startBeat = runningBeat,
                        durationBeats = duration,
                        hand = hand,
                        finger = finger,
                        measure = measure
                    )
                )
                runningBeat += duration
            }

            if (sectionNotes.isNotEmpty()) {
                val lastMeasure = sectionNotes.last().measure
                val measureRange = secObj.optString("measureRange", "")
                    .trim()
                    .ifBlank { "Measures $firstMeasure-$lastMeasure" }
                    .take(40)
                parsedSections.add(
                    TutorialSection(
                        title = secTitle.ifBlank { "Section ${sIdx + 1}" },
                        measureRange = measureRange,
                        coachingTip = secTip,
                        notes = sectionNotes
                    )
                )
            }
        }

        if (parsedSections.isEmpty()) {
            throw IllegalStateException("Generated arrangement had no playable notes.")
        }

        return SongTutorial(
            userId = userId,
            title = songTitle.trim().take(120),
            artist = artist.trim().ifBlank { "Custom Arrangement" }.take(120),
            sourceType = TutorialSource.CUSTOM_AI.wireValue,
            difficulty = difficulty.wireValue,
            bpm = bpm,
            keySignature = keySig,
            timeSignature = timeSig,
            arrangementSummary = summary,
            artworkUrl = artworkUrl.trim().take(500),
            bestAccuracy = 0L,
            practiceCount = 0L,
            sections = parsedSections
        )
    }
}
