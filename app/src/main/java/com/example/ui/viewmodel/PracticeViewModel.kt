package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.audio.MicAudioEvent
import com.example.audio.PhrasePreviewPlayer
import com.example.audio.PianoMicrophoneListener
import com.example.data.model.MidiNoteUtils
import com.example.data.model.NoteEvent
import com.example.data.model.PracticeMode
import com.example.data.model.PracticeSession
import com.example.data.model.SongTutorial
import com.example.data.model.TutorialDifficulty
import com.example.data.remote.TutorialAiRepository
import com.example.data.repository.StudioRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

enum class NoteStatus {
    UPCOMING,
    ACTIVE,
    HIT,
    MISSED
}

data class IndexedPracticeNote(
    val globalIndex: Int,
    val sectionIndex: Int,
    val note: NoteEvent
)

data class DetectedPitchDisplay(
    val midiNote: Int,
    val noteLabel: String,
    val centsOffset: Int,
    val isMatch: Boolean
)

data class SessionRecapState(
    val accuracyPercent: Int,
    val bestStreak: Int,
    val notesHit: Int,
    val notesTotal: Int,
    val missedNotesSummary: String,
    val isLoadingTips: Boolean,
    val coachTips: List<String>,
    val tipsError: String? = null
)

data class PracticeUiState(
    val tutorial: SongTutorial? = null,
    val allNotes: List<IndexedPracticeNote> = emptyList(),
    val activeRangeIndices: IntRange = IntRange.EMPTY,
    val selectedSectionIndex: Int? = null,
    val practiceMode: PracticeMode = PracticeMode.WAIT_FOR_NOTE,
    val tempoMultiplier: Float = 1.0f,
    val octaveForgiving: Boolean = false,
    val showFullKeyboard: Boolean = true,
    val isListening: Boolean = false,
    val isPreviewPlaying: Boolean = false,
    val currentNoteIndex: Int = 0,
    val currentBeat: Double = 0.0,
    val noteStatuses: Map<Int, NoteStatus> = emptyMap(),
    val micVolumeDb: Float = -60f,
    val liveDetectedPitch: DetectedPitchDisplay? = null,
    val feedbackBanner: String = "Tap Listen and play the highlighted amber key on your piano.",
    val feedbackIsCorrection: Boolean = false,
    val currentStreak: Int = 0,
    val bestStreak: Int = 0,
    val audioError: String? = null,
    val sessionRecap: SessionRecapState? = null
)

class PracticeViewModel(
    private val studioRepo: StudioRepository,
    private val aiRepo: TutorialAiRepository,
    private val currentUserId: String
) : ViewModel() {

    private val micListener = PianoMicrophoneListener()
    private val previewPlayer = PhrasePreviewPlayer()

    private var listenJob: Job? = null
    private var tempoTickerJob: Job? = null
    private var previewJob: Job? = null

    private val missedCounts = linkedMapOf<String, Int>()
    private val penalizedInWaitMode = hashSetOf<Int>()

    private val _uiState = MutableStateFlow(PracticeUiState())
    val uiState: StateFlow<PracticeUiState> = _uiState.asStateFlow()

    fun loadTutorial(tutorial: SongTutorial) {
        stopAllAudio()
        val indexed = mutableListOf<IndexedPracticeNote>()
        var idx = 0
        tutorial.sections.forEachIndexed { sIdx, section ->
            section.notes.sortedBy { it.startBeat }.forEach { note ->
                indexed.add(IndexedPracticeNote(idx++, sIdx, note))
            }
        }
        val range = if (indexed.isNotEmpty()) 0 until indexed.size else IntRange.EMPTY
        resetRunState(
            tutorial = tutorial,
            allNotes = indexed,
            range = range,
            sectionIndex = null
        )
    }

    fun selectSection(sectionIndex: Int?) {
        val state = _uiState.value
        val tutorial = state.tutorial ?: return
        val allNotes = state.allNotes
        if (allNotes.isEmpty()) return

        val indices = if (sectionIndex == null) {
            allNotes.indices
        } else {
            val matching = allNotes.filter { it.sectionIndex == sectionIndex }
            if (matching.isEmpty()) allNotes.indices
            else matching.first().globalIndex..matching.last().globalIndex
        }

        val wasListening = state.isListening
        stopTempoTicker()
        stopPreview()
        resetRunState(
            tutorial = tutorial,
            allNotes = allNotes,
            range = indices,
            sectionIndex = sectionIndex,
            keepListening = wasListening
        )
        if (wasListening && _uiState.value.practiceMode == PracticeMode.TEMPO_FLOW) {
            startTempoTicker()
        }
    }

    fun setPracticeMode(mode: PracticeMode) {
        val state = _uiState.value
        if (state.practiceMode == mode) return
        stopTempoTicker()
        _uiState.update {
            it.copy(
                practiceMode = mode,
                feedbackBanner = if (mode == PracticeMode.WAIT_FOR_NOTE) {
                    "Wait-for-Note mode: take your time — notes pause until you play the right key."
                } else {
                    "Tempo Flow mode: play along smoothly with the moving playhead."
                },
                feedbackIsCorrection = false
            )
        }
        if (state.isListening && mode == PracticeMode.TEMPO_FLOW) {
            startTempoTicker()
        }
    }

    fun setTempoMultiplier(multiplier: Float) {
        _uiState.update { it.copy(tempoMultiplier = multiplier.coerceIn(0.5f, 1.25f)) }
    }

    fun toggleOctaveForgiving() {
        _uiState.update { it.copy(octaveForgiving = !it.octaveForgiving) }
    }

    fun toggleFullKeyboard() {
        _uiState.update { it.copy(showFullKeyboard = !it.showFullKeyboard) }
    }

    fun restartPractice() {
        val state = _uiState.value
        val tutorial = state.tutorial ?: return
        val wasListening = state.isListening
        stopTempoTicker()
        stopPreview()
        resetRunState(
            tutorial = tutorial,
            allNotes = state.allNotes,
            range = state.activeRangeIndices,
            sectionIndex = state.selectedSectionIndex,
            keepListening = wasListening
        )
        if (wasListening && _uiState.value.practiceMode == PracticeMode.TEMPO_FLOW) {
            startTempoTicker()
        }
    }

    fun startListening() {
        if (_uiState.value.isListening) return
        stopPreview()
        _uiState.update {
            it.copy(
                isListening = true,
                audioError = null,
                sessionRecap = null,
                feedbackBanner = "Listening to your piano microphone — play ${currentTargetLabel()}!",
                feedbackIsCorrection = false
            )
        }

        listenJob = viewModelScope.launch {
            try {
                micListener.listen().collect { event ->
                    when (event) {
                        is MicAudioEvent.SignalLevel -> {
                            _uiState.update { it.copy(micVolumeDb = event.volumeDb) }
                        }
                        is MicAudioEvent.StablePitch -> {
                            handleDetectedPitch(
                                playedMidi = event.reading.midiNote,
                                playedLabel = event.reading.noteLabel,
                                cents = event.reading.centsOffset,
                                isNewOnset = event.isNewOnset
                            )
                        }
                        is MicAudioEvent.Error -> {
                            _uiState.update {
                                it.copy(
                                    isListening = false,
                                    audioError = event.message
                                )
                            }
                            stopTempoTicker()
                        }
                    }
                }
            } catch (e: CancellationException) {
                throw e
            }
        }

        if (_uiState.value.practiceMode == PracticeMode.TEMPO_FLOW) {
            startTempoTicker()
        }
    }

    fun stopListening() {
        listenJob?.cancel()
        listenJob = null
        stopTempoTicker()
        _uiState.update {
            it.copy(
                isListening = false,
                micVolumeDb = -60f,
                liveDetectedPitch = null
            )
        }
    }

    fun togglePreviewPlayback() {
        if (_uiState.value.isPreviewPlaying) {
            stopPreview()
            return
        }
        val state = _uiState.value
        val tutorial = state.tutorial ?: return
        if (state.activeRangeIndices.isEmpty()) return

        // Pause microphone listening during speaker preview to avoid acoustic feedback
        stopListening()

        val previewNotes = state.activeRangeIndices.mapNotNull { idx ->
            state.allNotes.getOrNull(idx)?.note
        }
        if (previewNotes.isEmpty()) return

        val effectiveBpm = (tutorial.bpm * state.tempoMultiplier).toInt().coerceIn(35, 220)
        _uiState.update {
            it.copy(
                isPreviewPlaying = true,
                feedbackBanner = "Playing audio preview — listen to the phrasing!",
                feedbackIsCorrection = false
            )
        }

        previewJob = viewModelScope.launch {
            try {
                previewPlayer.playPhrase(
                    notes = previewNotes,
                    bpm = effectiveBpm,
                    onBeatProgress = { beat ->
                        _uiState.update { it.copy(currentBeat = beat) }
                    },
                    onComplete = {
                        _uiState.update {
                            val resetBeat = it.allNotes.getOrNull(it.currentNoteIndex)?.note?.startBeat ?: 0.0
                            it.copy(
                                isPreviewPlaying = false,
                                currentBeat = resetBeat,
                                feedbackBanner = "Your turn! Tap Listen and play ${currentTargetLabel()}."
                            )
                        }
                    }
                )
            } catch (e: CancellationException) {
                throw e
            }
        }
    }

    fun dismissRecap() {
        _uiState.update { it.copy(sessionRecap = null) }
    }

    private fun stopPreview() {
        previewJob?.cancel()
        previewJob = null
        if (_uiState.value.isPreviewPlaying) {
            _uiState.update { it.copy(isPreviewPlaying = false) }
        }
    }

    private fun stopTempoTicker() {
        tempoTickerJob?.cancel()
        tempoTickerJob = null
    }

    private fun startTempoTicker() {
        stopTempoTicker()
        tempoTickerJob = viewModelScope.launch {
            var lastTimeMs = System.currentTimeMillis()
            while (isActive) {
                delay(16L)
                val now = System.currentTimeMillis()
                val dtSec = (now - lastTimeMs).coerceIn(1L, 100L) / 1000.0
                lastTimeMs = now

                val state = _uiState.value
                val tutorial = state.tutorial ?: break
                if (!state.isListening || state.practiceMode != PracticeMode.TEMPO_FLOW) break
                if (state.activeRangeIndices.isEmpty()) break

                val beatsPerSec = (tutorial.bpm * state.tempoMultiplier) / 60.0
                val nextBeat = state.currentBeat + dtSec * beatsPerSec

                var nextIdx = state.currentNoteIndex
                val updatedStatuses = state.noteStatuses.toMutableMap()
                var newStreak = state.currentStreak
                var banner = state.feedbackBanner
                var isCorrection = state.feedbackIsCorrection

                while (nextIdx <= state.activeRangeIndices.last) {
                    val item = state.allNotes[nextIdx]
                    val missDeadline = item.note.startBeat + item.note.durationBeats + 0.35
                    if (nextBeat > missDeadline) {
                        if (updatedStatuses[nextIdx] != NoteStatus.HIT) {
                            updatedStatuses[nextIdx] = NoteStatus.MISSED
                            val label = item.note.noteLabel
                            missedCounts[label] = (missedCounts[label] ?: 0) + 1
                            newStreak = 0
                            banner = "Missed $label — watch ahead on the amber bar"
                            isCorrection = true
                        }
                        nextIdx++
                        if (nextIdx <= state.activeRangeIndices.last &&
                            updatedStatuses[nextIdx] == NoteStatus.UPCOMING
                        ) {
                            updatedStatuses[nextIdx] = NoteStatus.ACTIVE
                        }
                    } else {
                        break
                    }
                }

                if (nextIdx > state.activeRangeIndices.last) {
                    if (state.selectedSectionIndex != null) {
                        // Seamless section loop
                        resetSectionForLoop(state.activeRangeIndices)
                    } else {
                        _uiState.update {
                            it.copy(
                                noteStatuses = updatedStatuses,
                                currentStreak = newStreak
                            )
                        }
                        completeFullRun()
                    }
                } else {
                    _uiState.update {
                        it.copy(
                            currentBeat = nextBeat,
                            currentNoteIndex = nextIdx,
                            noteStatuses = updatedStatuses,
                            currentStreak = newStreak,
                            feedbackBanner = banner,
                            feedbackIsCorrection = isCorrection
                        )
                    }
                }
            }
        }
    }

    private fun handleDetectedPitch(
        playedMidi: Int,
        playedLabel: String,
        cents: Int,
        isNewOnset: Boolean
    ) {
        val state = _uiState.value
        val targetItem = state.allNotes.getOrNull(state.currentNoteIndex) ?: return
        val targetMidi = targetItem.note.midiNote.toInt()
        val isMatch = if (state.octaveForgiving) {
            (playedMidi % 12) == (targetMidi % 12)
        } else {
            playedMidi == targetMidi
        }

        val detectedDisplay = DetectedPitchDisplay(
            midiNote = playedMidi,
            noteLabel = playedLabel,
            centsOffset = cents,
            isMatch = isMatch
        )

        if (state.practiceMode == PracticeMode.WAIT_FOR_NOTE) {
            if (isMatch) {
                val updatedStatuses = state.noteStatuses.toMutableMap()
                if (updatedStatuses[state.currentNoteIndex] != NoteStatus.MISSED) {
                    updatedStatuses[state.currentNoteIndex] = NoteStatus.HIT
                }
                val newStreak = state.currentStreak + 1
                val newBest = maxOf(state.bestStreak, newStreak)
                val nextIndex = state.currentNoteIndex + 1

                if (nextIndex > state.activeRangeIndices.last) {
                    if (state.selectedSectionIndex != null) {
                        _uiState.update {
                            it.copy(
                                liveDetectedPitch = detectedDisplay,
                                currentStreak = newStreak,
                                bestStreak = newBest,
                                feedbackBanner = "Great phrase! Looping section again...",
                                feedbackIsCorrection = false
                            )
                        }
                        resetSectionForLoop(state.activeRangeIndices)
                    } else {
                        _uiState.update {
                            it.copy(
                                liveDetectedPitch = detectedDisplay,
                                noteStatuses = updatedStatuses,
                                currentStreak = newStreak,
                                bestStreak = newBest
                            )
                        }
                        completeFullRun()
                    }
                } else {
                    updatedStatuses[nextIndex] = NoteStatus.ACTIVE
                    val nextNote = state.allNotes[nextIndex].note
                    _uiState.update {
                        it.copy(
                            liveDetectedPitch = detectedDisplay,
                            currentNoteIndex = nextIndex,
                            currentBeat = nextNote.startBeat,
                            noteStatuses = updatedStatuses,
                            currentStreak = newStreak,
                            bestStreak = newBest,
                            feedbackBanner = "Spot on (${targetItem.note.noteLabel})! Next: ${nextNote.noteLabel} (finger ${nextNote.finger})",
                            feedbackIsCorrection = false
                        )
                    }
                }
            } else if (isNewOnset) {
                val updatedStatuses = state.noteStatuses.toMutableMap()
                if (penalizedInWaitMode.add(state.currentNoteIndex)) {
                    updatedStatuses[state.currentNoteIndex] = NoteStatus.MISSED
                    val label = targetItem.note.noteLabel
                    missedCounts[label] = (missedCounts[label] ?: 0) + 1
                }
                val hint = MidiNoteUtils.buildCorrectionHint(playedMidi, targetMidi)
                _uiState.update {
                    it.copy(
                        liveDetectedPitch = detectedDisplay,
                        noteStatuses = updatedStatuses,
                        currentStreak = 0,
                        feedbackBanner = hint,
                        feedbackIsCorrection = true
                    )
                }
            } else {
                _uiState.update { it.copy(liveDetectedPitch = detectedDisplay) }
            }
        } else {
            // TEMPO_FLOW mode
            val windowMin = targetItem.note.startBeat - 0.55
            val windowMax = targetItem.note.startBeat + targetItem.note.durationBeats + 0.35
            if (isMatch && state.currentBeat in windowMin..windowMax) {
                val updatedStatuses = state.noteStatuses.toMutableMap()
                updatedStatuses[state.currentNoteIndex] = NoteStatus.HIT
                val newStreak = state.currentStreak + 1
                val newBest = maxOf(state.bestStreak, newStreak)
                val nextIndex = state.currentNoteIndex + 1

                if (nextIndex > state.activeRangeIndices.last) {
                    _uiState.update {
                        it.copy(
                            liveDetectedPitch = detectedDisplay,
                            noteStatuses = updatedStatuses,
                            currentStreak = newStreak,
                            bestStreak = newBest
                        )
                    }
                    if (state.selectedSectionIndex != null) {
                        resetSectionForLoop(state.activeRangeIndices)
                    } else {
                        completeFullRun()
                    }
                } else {
                    if (updatedStatuses[nextIndex] == NoteStatus.UPCOMING) {
                        updatedStatuses[nextIndex] = NoteStatus.ACTIVE
                    }
                    _uiState.update {
                        it.copy(
                            liveDetectedPitch = detectedDisplay,
                            currentNoteIndex = nextIndex,
                            noteStatuses = updatedStatuses,
                            currentStreak = newStreak,
                            bestStreak = newBest,
                            feedbackBanner = "Nice ${targetItem.note.noteLabel}!",
                            feedbackIsCorrection = false
                        )
                    }
                }
            } else if (!isMatch && isNewOnset) {
                val hint = MidiNoteUtils.buildCorrectionHint(playedMidi, targetMidi)
                _uiState.update {
                    it.copy(
                        liveDetectedPitch = detectedDisplay,
                        feedbackBanner = hint,
                        feedbackIsCorrection = true
                    )
                }
            } else {
                _uiState.update { it.copy(liveDetectedPitch = detectedDisplay) }
            }
        }
    }

    private fun resetSectionForLoop(range: IntRange) {
        val state = _uiState.value
        val firstIndex = range.first
        val firstBeat = state.allNotes.getOrNull(firstIndex)?.note?.startBeat ?: 0.0
        val statuses = buildMap {
            range.forEach { idx ->
                put(idx, if (idx == firstIndex) NoteStatus.ACTIVE else NoteStatus.UPCOMING)
            }
        }
        penalizedInWaitMode.clear()
        _uiState.update {
            it.copy(
                currentNoteIndex = firstIndex,
                currentBeat = firstBeat,
                noteStatuses = statuses
            )
        }
    }

    private fun completeFullRun() {
        stopListening()
        val state = _uiState.value
        val tutorial = state.tutorial ?: return
        val range = state.activeRangeIndices
        val total = range.count().coerceAtLeast(1)
        val hitCount = range.count { idx -> state.noteStatuses[idx] == NoteStatus.HIT }
        val accuracy = ((hitCount * 100.0) / total).toInt().coerceIn(0, 100)
        val missedSummary = missedCounts.entries
            .sortedByDescending { it.value }
            .take(5)
            .joinToString(", ") { "${it.key} (${it.value}x)" }
            .ifBlank { "No wrong notes — clean take!" }

        _uiState.update {
            it.copy(
                feedbackBanner = "Song complete! $accuracy% accuracy",
                feedbackIsCorrection = false,
                sessionRecap = SessionRecapState(
                    accuracyPercent = accuracy,
                    bestStreak = state.bestStreak,
                    notesHit = hitCount,
                    notesTotal = total,
                    missedNotesSummary = missedSummary,
                    isLoadingTips = true,
                    coachTips = emptyList()
                )
            )
        }

        viewModelScope.launch {
            try {
                val newBestAccuracy = maxOf(tutorial.bestAccuracy, accuracy.toLong())
                val newPracticeCount = tutorial.practiceCount + 1L
                if (tutorial.id.isNotBlank()) {
                    studioRepo.updateTutorialProgress(
                        userId = currentUserId,
                        tutorialId = tutorial.id,
                        bestAccuracy = newBestAccuracy,
                        practiceCount = newPracticeCount
                    )
                    _uiState.update { current ->
                        current.copy(
                            tutorial = current.tutorial?.copy(
                                bestAccuracy = newBestAccuracy,
                                practiceCount = newPracticeCount
                            )
                        )
                    }
                }

                val session = PracticeSession(
                    userId = currentUserId,
                    tutorialId = tutorial.id.ifBlank { "studio_session" },
                    songTitle = tutorial.title,
                    practiceMode = state.practiceMode.wireValue,
                    accuracyPercent = accuracy.toLong(),
                    bestStreak = state.bestStreak.toLong(),
                    notesHit = hitCount.toLong(),
                    notesTotal = total.toLong(),
                    missedNotesSummary = missedSummary,
                    aiCoachTips = emptyList()
                )
                val savedSessionId = studioRepo.saveSession(currentUserId, session).getOrNull()

                val difficulty = TutorialDifficulty.fromWire(tutorial.difficulty)
                val tipsResult = aiRepo.generateCoachTips(
                    songTitle = tutorial.title,
                    difficulty = difficulty,
                    accuracyPercent = accuracy,
                    bestStreak = state.bestStreak,
                    missedNotesSummary = missedSummary
                )

                tipsResult.fold(
                    onSuccess = { tips ->
                        if (savedSessionId != null) {
                            studioRepo.updateSessionCoachTips(currentUserId, savedSessionId, tips)
                        }
                        _uiState.update { current ->
                            current.copy(
                                sessionRecap = current.sessionRecap?.copy(
                                    isLoadingTips = false,
                                    coachTips = tips,
                                    tipsError = null
                                )
                            )
                        }
                    },
                    onFailure = { err ->
                        _uiState.update { current ->
                            current.copy(
                                sessionRecap = current.sessionRecap?.copy(
                                    isLoadingTips = false,
                                    tipsError = err.localizedMessage ?: "AI Coach tips unavailable right now."
                                )
                            )
                        }
                    }
                )
            } catch (e: CancellationException) {
                throw e
            }
        }
    }

    private fun resetRunState(
        tutorial: SongTutorial,
        allNotes: List<IndexedPracticeNote>,
        range: IntRange,
        sectionIndex: Int?,
        keepListening: Boolean = false
    ) {
        missedCounts.clear()
        penalizedInWaitMode.clear()
        val firstIndex = if (range.isEmpty()) 0 else range.first
        val firstBeat = allNotes.getOrNull(firstIndex)?.note?.startBeat ?: 0.0
        val statuses = buildMap {
            range.forEach { idx ->
                put(idx, if (idx == firstIndex) NoteStatus.ACTIVE else NoteStatus.UPCOMING)
            }
        }
        val targetLabel = allNotes.getOrNull(firstIndex)?.note?.noteLabel ?: "C4"

        _uiState.update {
            it.copy(
                tutorial = tutorial,
                allNotes = allNotes,
                activeRangeIndices = range,
                selectedSectionIndex = sectionIndex,
                isListening = keepListening,
                isPreviewPlaying = false,
                currentNoteIndex = firstIndex,
                currentBeat = firstBeat,
                noteStatuses = statuses,
                currentStreak = 0,
                bestStreak = 0,
                liveDetectedPitch = null,
                audioError = null,
                sessionRecap = null,
                feedbackBanner = if (keepListening) {
                    "Listening — play $targetLabel to begin!"
                } else {
                    "Tap Listen and play $targetLabel on your piano."
                },
                feedbackIsCorrection = false
            )
        }
    }

    private fun currentTargetLabel(): String {
        val state = _uiState.value
        return state.allNotes.getOrNull(state.currentNoteIndex)?.note?.noteLabel ?: "C4"
    }

    fun stopAllAudio() {
        stopListening()
        stopPreview()
    }

    override fun onCleared() {
        super.onCleared()
        stopAllAudio()
    }
}
