package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.model.OnlineSongCandidate
import com.example.data.model.SongTutorial
import com.example.data.model.TutorialDifficulty
import com.example.data.remote.MusicCatalogRepository
import com.example.data.remote.TutorialAiRepository
import com.example.data.repository.StudioRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

sealed interface CatalogSearchState {
    data object Idle : CatalogSearchState
    data object Searching : CatalogSearchState
    data class Results(val query: String, val items: List<OnlineSongCandidate>) : CatalogSearchState
    data class Error(val message: String) : CatalogSearchState
}

sealed interface GenerationUiState {
    data object Idle : GenerationUiState
    data class Generating(val songTitle: String, val stageText: String) : GenerationUiState
    data class Success(val tutorial: SongTutorial) : GenerationUiState
    data class Error(val message: String) : GenerationUiState
}

class SongCreatorViewModel(
    private val catalogRepo: MusicCatalogRepository,
    private val aiRepo: TutorialAiRepository,
    private val studioRepo: StudioRepository,
    private val currentUserId: String
) : ViewModel() {

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _selectedDifficulty = MutableStateFlow(TutorialDifficulty.BEGINNER)
    val selectedDifficulty: StateFlow<TutorialDifficulty> = _selectedDifficulty.asStateFlow()

    private val _searchState = MutableStateFlow<CatalogSearchState>(CatalogSearchState.Idle)
    val searchState: StateFlow<CatalogSearchState> = _searchState.asStateFlow()

    private val _generationState = MutableStateFlow<GenerationUiState>(GenerationUiState.Idle)
    val generationState: StateFlow<GenerationUiState> = _generationState.asStateFlow()

    fun updateSearchQuery(query: String) {
        _searchQuery.value = query
        if (query.isBlank()) {
            _searchState.value = CatalogSearchState.Idle
        }
    }

    fun selectDifficulty(difficulty: TutorialDifficulty) {
        _selectedDifficulty.value = difficulty
    }

    fun searchSongs(overrideQuery: String? = null) {
        val query = (overrideQuery ?: _searchQuery.value).trim()
        if (query.isBlank()) {
            _searchState.value = CatalogSearchState.Idle
            return
        }
        _searchQuery.value = query
        viewModelScope.launch {
            _searchState.value = CatalogSearchState.Searching
            try {
                catalogRepo.searchOnlineSongs(query)
                    .onSuccess { results ->
                        _searchState.value = CatalogSearchState.Results(query, results)
                    }
                    .onFailure { err ->
                        _searchState.value = CatalogSearchState.Error(
                            err.localizedMessage ?: "Online catalog search failed. You can still generate directly by title."
                        )
                    }
            } catch (e: CancellationException) {
                throw e
            }
        }
    }

    fun generateTutorialFromCandidate(candidate: OnlineSongCandidate) {
        generateTutorial(
            title = candidate.title,
            artist = candidate.artist,
            genre = candidate.genre,
            artworkUrl = candidate.artworkUrl
        )
    }

    fun generateTutorialFromQuery(customTitle: String) {
        val clean = customTitle.trim()
        if (clean.isBlank()) return
        generateTutorial(
            title = clean,
            artist = "Requested Song",
            genre = "Piano Tutorial",
            artworkUrl = ""
        )
    }

    private fun generateTutorial(
        title: String,
        artist: String,
        genre: String,
        artworkUrl: String
    ) {
        if (_generationState.value is GenerationUiState.Generating) return
        val difficulty = _selectedDifficulty.value

        viewModelScope.launch {
            _generationState.value = GenerationUiState.Generating(
                songTitle = title,
                stageText = "Preparing AI piano arranger..."
            )
            try {
                val aiResult = aiRepo.generateSongTutorial(
                    userId = currentUserId,
                    songTitle = title,
                    artist = artist,
                    genre = genre,
                    artworkUrl = artworkUrl,
                    difficulty = difficulty,
                    onStageProgress = { stage ->
                        _generationState.value = GenerationUiState.Generating(
                            songTitle = title,
                            stageText = stage
                        )
                    }
                )

                aiResult.fold(
                    onSuccess = { generated ->
                        _generationState.value = GenerationUiState.Generating(
                            songTitle = title,
                            stageText = "Saving tutorial to your studio..."
                        )
                        val saveResult = studioRepo.saveTutorial(currentUserId, generated)
                        saveResult.fold(
                            onSuccess = { savedId ->
                                _generationState.value = GenerationUiState.Success(
                                    generated.copy(id = savedId)
                                )
                            },
                            onFailure = { err ->
                                _generationState.value = GenerationUiState.Error(
                                    err.localizedMessage ?: "Generated tutorial could not be saved."
                                )
                            }
                        )
                    },
                    onFailure = { err ->
                        _generationState.value = GenerationUiState.Error(
                            err.localizedMessage ?: "Failed to generate tutorial."
                        )
                    }
                )
            } catch (e: CancellationException) {
                throw e
            }
        }
    }

    fun resetGenerationState() {
        _generationState.value = GenerationUiState.Idle
    }
}
