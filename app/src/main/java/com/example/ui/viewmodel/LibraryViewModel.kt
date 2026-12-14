package com.example.ui.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.model.PracticeSession
import com.example.data.model.SongTutorial
import com.example.data.repository.StudioRepository
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

class LibraryViewModel(
    private val repository: StudioRepository,
    private val currentUserId: String
) : ViewModel() {

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    val tutorialsState: StateFlow<UiState<List<SongTutorial>>> =
        repository.observeTutorials(currentUserId)
            .map<List<SongTutorial>, UiState<List<SongTutorial>>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(TAG, "Error observing tutorials", rootError)
                emit(UiState.Error(rootError.localizedMessage ?: "Failed to load song library."))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = UiState.Loading
            )

    val sessionsState: StateFlow<UiState<List<PracticeSession>>> =
        repository.observeSessions(currentUserId)
            .map<List<PracticeSession>, UiState<List<PracticeSession>>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(TAG, "Error observing sessions", rootError)
                emit(UiState.Error(rootError.localizedMessage ?: "Failed to load practice history."))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = UiState.Loading
            )

    init {
        viewModelScope.launch {
            val result = repository.ensureCuratedStarterSongs(currentUserId)
            result.onFailure { err ->
                Log.w(TAG, "Starter songs seed check failed", err)
            }
        }
    }

    fun deleteTutorial(tutorialId: String) {
        viewModelScope.launch {
            repository.deleteTutorial(currentUserId, tutorialId)
                .onSuccess {
                    _statusMessage.value = "Removed tutorial from your studio."
                }
                .onFailure { err ->
                    _statusMessage.value = err.localizedMessage ?: "Could not delete tutorial."
                }
        }
    }

    fun clearStatusMessage() {
        _statusMessage.value = null
    }

    private companion object {
        const val TAG = "LibraryVM"
        const val STOP_TIMEOUT_MILLIS = 5000L
    }
}
