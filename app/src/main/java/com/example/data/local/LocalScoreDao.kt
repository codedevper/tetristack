package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface LocalScoreDao {
    @Query("SELECT * FROM local_scores ORDER BY playedAtMillis DESC")
    fun observeRecentScores(): Flow<List<LocalScoreEntity>>

    @Query("SELECT * FROM local_scores ORDER BY score DESC LIMIT 50")
    fun observeTopScores(): Flow<List<LocalScoreEntity>>

    @Query("SELECT MAX(score) FROM local_scores")
    fun observeBestScore(): Flow<Int?>

    @Query("SELECT COUNT(*) FROM local_scores WHERE syncedToCloud = 0")
    fun observePendingSyncCount(): Flow<Int>

    @Query("SELECT * FROM local_scores WHERE syncedToCloud = 0 ORDER BY playedAtMillis ASC")
    suspend fun getPendingScores(): List<LocalScoreEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertScore(score: LocalScoreEntity)

    @Query("UPDATE local_scores SET syncedToCloud = 1, ownerUid = :uid WHERE id = :id")
    suspend fun markSynced(id: String, uid: String)

    @Query("DELETE FROM local_scores WHERE id = :id")
    suspend fun deleteScoreById(id: String)
}
