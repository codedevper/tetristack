package com.example.data.remote

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class LeaderboardEntry(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val score: Long = 0L,
    val lines: Long = 0L,
    val level: Long = 1L,
    val gamesPlayed: Long = 1L,
    val mode: String = "MARATHON",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CloudGameScore(
    @DocumentId val id: String = "",
    val userId: String = "",
    val score: Long = 0L,
    val lines: Long = 0L,
    val level: Long = 1L,
    val durationSec: Long = 0L,
    val mode: String = "MARATHON",
    @ServerTimestamp val createdAt: Timestamp? = null
)
