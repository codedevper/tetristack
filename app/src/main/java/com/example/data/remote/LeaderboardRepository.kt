package com.example.data.remote

import com.example.data.local.LocalScoreDao
import com.example.data.local.LocalScoreEntity
import com.google.firebase.Firebase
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

class LeaderboardRepository(
    private val db: FirebaseFirestore,
    private val localDao: LocalScoreDao,
    private val auth: FirebaseAuth = Firebase.auth
) {
    private fun requireUserId(): String {
        return auth.currentUser?.uid?.takeIf { it.isNotBlank() }
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
    }

    fun observeGlobalLeaderboard(): Flow<List<LeaderboardEntry>> = flow {
        val uid = requireUserId()
        val path = "leaderboard"
        emitAll(
            db.collection(path)
                .whereGreaterThanOrEqualTo("score", 0L)
                .orderBy("score", Query.Direction.DESCENDING)
                .limit(50L)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        LeaderboardEntry::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun syncPendingScores(rawDisplayName: String?): Result<Int> {
        var currentPath = "leaderboard"
        return try {
            val uid = requireUserId()
            val safeName = (rawDisplayName?.trim()?.takeIf { it.isNotEmpty() } ?: "Arcade Player")
                .take(40)
            val pending = localDao.getPendingScores()
            if (pending.isEmpty()) return Result.success(0)

            var syncedCount = 0
            for (local in pending) {
                if (!VALID_ID_REGEX.matches(local.id)) continue

                val safeScore = local.score.toLong().coerceIn(0L, 10_000_000L)
                val safeLines = local.lines.toLong().coerceIn(0L, 100_000L)
                val safeLevel = local.level.toLong().coerceIn(1L, 99L)
                val safeDuration = local.durationSec.toLong().coerceIn(0L, 86_400L)
                val safeMode = if (local.mode == "SPRINT") "SPRINT" else "MARATHON"

                // 1. Save individual run to /users/{uid}/scores/{scoreId}
                val scoreDocRef = db.collection("users")
                    .document(uid)
                    .collection("scores")
                    .document(local.id)
                currentPath = scoreDocRef.path

                val existingRun = scoreDocRef.get().await()
                if (!existingRun.exists()) {
                    val runPayload = mapOf(
                        "userId" to uid,
                        "score" to safeScore,
                        "lines" to safeLines,
                        "level" to safeLevel,
                        "durationSec" to safeDuration,
                        "mode" to safeMode,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                    scoreDocRef.set(runPayload).await()
                }

                // 2. Upsert personal best on /leaderboard/{uid}
                val leaderboardRef = db.collection("leaderboard").document(uid)
                currentPath = leaderboardRef.path
                val existingBoard = leaderboardRef.get().await()

                if (!existingBoard.exists()) {
                    val createPayload = mapOf(
                        "userId" to uid,
                        "displayName" to safeName,
                        "score" to safeScore,
                        "lines" to safeLines,
                        "level" to safeLevel,
                        "gamesPlayed" to 1L,
                        "mode" to safeMode,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                    leaderboardRef.set(createPayload).await()
                } else {
                    val prevScore = (existingBoard.getLong("score") ?: 0L).coerceAtLeast(0L)
                    val prevLines = (existingBoard.getLong("lines") ?: 0L).coerceAtLeast(0L)
                    val prevLevel = (existingBoard.getLong("level") ?: 1L).coerceAtLeast(1L)
                    val prevGames = (existingBoard.getLong("gamesPlayed") ?: 0L).coerceAtLeast(0L)
                    val prevMode = existingBoard.getString("mode")
                        ?.takeIf { it == "MARATHON" || it == "SPRINT" } ?: "MARATHON"

                    val isNewBest = safeScore >= prevScore
                    val updatePayload = mapOf(
                        "displayName" to safeName,
                        "score" to maxOf(prevScore, safeScore),
                        "lines" to if (isNewBest) safeLines else prevLines,
                        "level" to if (isNewBest) safeLevel else prevLevel,
                        "gamesPlayed" to (prevGames + 1L).coerceAtMost(1_000_000L),
                        "mode" to if (isNewBest) safeMode else prevMode,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                    leaderboardRef.update(updatePayload).await()
                }

                localDao.markSynced(local.id, uid)
                syncedCount++
            }
            Result.success(syncedCount)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, currentPath)
            Result.failure(e)
        }
    }

    suspend fun saveLocalAndTrySync(
        score: LocalScoreEntity,
        displayName: String?
    ): Result<Int> {
        localDao.insertScore(score)
        return syncPendingScores(displayName)
    }

    private companion object {
        val VALID_ID_REGEX = Regex("^[a-zA-Z0-9_\\-]+$")
    }
}
