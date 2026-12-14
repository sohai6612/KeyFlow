package com.example.data.repository

import android.content.Context
import com.example.R
import com.example.core.OperationType
import com.example.core.handleFirestoreError
import com.example.data.CuratedSongs
import com.example.data.model.NoteEvent
import com.example.data.model.PracticeMode
import com.example.data.model.PracticeSession
import com.example.data.model.SongTutorial
import com.example.data.model.TutorialDifficulty
import com.example.data.model.TutorialSection
import com.example.data.model.TutorialSource
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class StudioRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")

    private fun tutorialsCollection(userId: String) =
        db.collection("users").document(userId).collection("tutorials")

    private fun sessionsCollection(userId: String) =
        db.collection("users").document(userId).collection("sessions")

    fun observeTutorials(userId: String): Flow<List<SongTutorial>> = flow {
        require(userId.isNotBlank()) { "userId must not be blank" }
        val path = "users/$userId/tutorials"
        emitAll(
            tutorialsCollection(userId)
                .orderBy("updatedAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        SongTutorial::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.updatedAt ?: it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeSessions(userId: String): Flow<List<PracticeSession>> = flow {
        require(userId.isNotBlank()) { "userId must not be blank" }
        val path = "users/$userId/sessions"
        emitAll(
            sessionsCollection(userId)
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(30)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        PracticeSession::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun ensureCuratedStarterSongs(userId: String): Result<Unit> {
        val path = "users/$userId/tutorials"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user changed; refusing cross-user write." }
            val existing = tutorialsCollection(uid).limit(1).get().await()
            if (existing.isEmpty) {
                val batch = db.batch()
                CuratedSongs.starterTutorials(uid).forEach { (docId, tutorial) ->
                    val docRef = tutorialsCollection(uid).document(docId)
                    batch.set(docRef, toTutorialCreateMap(uid, tutorial))
                }
                batch.commit().await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun saveTutorial(userId: String, tutorial: SongTutorial): Result<String> {
        var docPath = "users/$userId/tutorials"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user changed; refusing cross-user write." }
            val docRef = tutorialsCollection(uid).document()
            docPath = docRef.path
            docRef.set(toTutorialCreateMap(uid, tutorial)).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateTutorialProgress(
        userId: String,
        tutorialId: String,
        bestAccuracy: Long,
        practiceCount: Long
    ): Result<Unit> {
        val docPath = "users/$userId/tutorials/$tutorialId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user changed; refusing cross-user write." }
            require(tutorialId.isNotBlank()) { "tutorialId must not be blank" }
            tutorialsCollection(uid).document(tutorialId).update(
                mapOf(
                    "bestAccuracy" to bestAccuracy.coerceIn(0L, 100L),
                    "practiceCount" to practiceCount.coerceIn(0L, 100000L),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteTutorial(userId: String, tutorialId: String): Result<Unit> {
        val docPath = "users/$userId/tutorials/$tutorialId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user changed; refusing cross-user write." }
            require(tutorialId.isNotBlank()) { "tutorialId must not be blank" }
            tutorialsCollection(uid).document(tutorialId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun saveSession(userId: String, session: PracticeSession): Result<String> {
        var docPath = "users/$userId/sessions"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user changed; refusing cross-user write." }
            val docRef = sessionsCollection(uid).document()
            docPath = docRef.path
            docRef.set(toSessionCreateMap(uid, session)).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateSessionCoachTips(
        userId: String,
        sessionId: String,
        tips: List<String>
    ): Result<Unit> {
        val docPath = "users/$userId/sessions/$sessionId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user changed; refusing cross-user write." }
            require(sessionId.isNotBlank()) { "sessionId must not be blank" }
            val cleanTips = tips.map { it.trim().take(280) }.filter { it.isNotEmpty() }.take(10)
            sessionsCollection(uid).document(sessionId).update(
                mapOf(
                    "aiCoachTips" to cleanTips,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    private fun toTutorialCreateMap(uid: String, tutorial: SongTutorial): Map<String, Any> {
        val safeTitle = tutorial.title.trim().ifBlank { "Untitled Song" }.take(120)
        val safeArtist = tutorial.artist.trim().ifBlank { "Studio Arrangement" }.take(120)
        val safeSource = TutorialSource.fromWire(tutorial.sourceType).wireValue
        val safeDifficulty = TutorialDifficulty.fromWire(tutorial.difficulty).wireValue
        val safeSections = tutorial.sections.take(20).ifEmpty {
            listOf(
                TutorialSection(
                    title = "Main Melody",
                    measureRange = "Measures 1-4",
                    coachingTip = "Follow the highlighted ivory keys.",
                    notes = listOf(NoteEvent())
                )
            )
        }.map { section ->
            mapOf(
                "title" to section.title.trim().ifBlank { "Section" }.take(100),
                "measureRange" to section.measureRange.trim().ifBlank { "Measures 1-4" }.take(40),
                "coachingTip" to section.coachingTip.trim().take(260),
                "notes" to section.notes.map { note ->
                    mapOf(
                        "midiNote" to note.midiNote.coerceIn(21L, 108L),
                        "noteLabel" to note.noteLabel.trim().ifBlank { "C4" }.take(8),
                        "startBeat" to note.startBeat.coerceAtLeast(0.0),
                        "durationBeats" to note.durationBeats.coerceIn(0.25, 8.0),
                        "hand" to if (note.hand == "LH") "LH" else "RH",
                        "finger" to note.finger.coerceIn(1L, 5L),
                        "measure" to note.measure.coerceAtLeast(1L)
                    )
                }
            )
        }

        return mapOf(
            "userId" to uid,
            "title" to safeTitle,
            "artist" to safeArtist,
            "sourceType" to safeSource,
            "difficulty" to safeDifficulty,
            "bpm" to tutorial.bpm.coerceIn(30L, 240L),
            "keySignature" to tutorial.keySignature.trim().ifBlank { "C Major" }.take(32),
            "timeSignature" to tutorial.timeSignature.trim().ifBlank { "4/4" }.take(16),
            "arrangementSummary" to tutorial.arrangementSummary.trim().take(500),
            "artworkUrl" to tutorial.artworkUrl.trim().take(500),
            "bestAccuracy" to tutorial.bestAccuracy.coerceIn(0L, 100L),
            "practiceCount" to tutorial.practiceCount.coerceIn(0L, 100000L),
            "sections" to safeSections,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
    }

    private fun toSessionCreateMap(uid: String, session: PracticeSession): Map<String, Any> {
        val safeTutorialId = session.tutorialId.trim()
            .replace(Regex("[^a-zA-Z0-9_\\-]"), "_")
            .ifBlank { "unknown_tutorial" }
            .take(128)
        val safeMode = PracticeMode.fromWire(session.practiceMode).wireValue
        val safeTips = session.aiCoachTips.map { it.trim().take(280) }.filter { it.isNotEmpty() }.take(10)

        return mapOf(
            "userId" to uid,
            "tutorialId" to safeTutorialId,
            "songTitle" to session.songTitle.trim().ifBlank { "Piano Session" }.take(120),
            "practiceMode" to safeMode,
            "accuracyPercent" to session.accuracyPercent.coerceIn(0L, 100L),
            "bestStreak" to session.bestStreak.coerceIn(0L, 10000L),
            "notesHit" to session.notesHit.coerceIn(0L, 10000L),
            "notesTotal" to session.notesTotal.coerceIn(1L, 10000L),
            "missedNotesSummary" to session.missedNotesSummary.trim().take(500),
            "aiCoachTips" to safeTips,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
    }
}
