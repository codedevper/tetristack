package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "local_scores")
data class LocalScoreEntity(
    @PrimaryKey val id: String,
    val score: Int,
    val lines: Int,
    val level: Int,
    val durationSec: Int,
    val mode: String,
    val playedAtMillis: Long,
    val syncedToCloud: Boolean = false,
    val ownerUid: String? = null
)
