package com.example.ui.leaderboard

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.LocalScoreDao
import com.example.data.remote.LeaderboardEntry
import com.example.data.remote.LeaderboardRepository
import com.example.ui.UiState
import com.example.util.NetworkMonitor
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class LeaderboardViewModel(
    private val repository: LeaderboardRepository,
    localDao: LocalScoreDao,
    networkMonitor: NetworkMonitor,
    private val currentUserId: String,
    private val displayName: String
) : ViewModel() {

    val leaderboardState: StateFlow<UiState<List<LeaderboardEntry>>> =
        repository.observeGlobalLeaderboard()
            .map<List<LeaderboardEntry>, UiState<List<LeaderboardEntry>>> { entries ->
                UiState.Success(entries)
            }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(TAG, "Error observing global leaderboard", rootError)
                emit(UiState.Error(rootError.localizedMessage ?: "Failed to load global leaderboard"))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = UiState.Loading
            )

    private val _isSyncing = MutableStateFlow(false)
    val isSyncing: StateFlow<Boolean> = _isSyncing.asStateFlow()

    private val _syncMessage = MutableStateFlow<String?>(null)
    val syncMessage: StateFlow<String?> = _syncMessage.asStateFlow()

    val isOnline: StateFlow<Boolean> = networkMonitor.isOnline

    init {
        // Automatically sync pending offline scores whenever device is online & signed in
        viewModelScope.launch {
            combine(
                networkMonitor.isOnline,
                localDao.observePendingSyncCount()
            ) { online, pending -> online && pending > 0 }
                .distinctUntilChanged()
                .collect { shouldSync ->
                    if (shouldSync) {
                        syncPendingScores(silent = true)
                    }
                }
        }
    }

    fun syncPendingScores(silent: Boolean = false) {
        if (_isSyncing.value) return
        viewModelScope.launch {
            _isSyncing.value = true
            val result = repository.syncPendingScores(displayName)
            _isSyncing.value = false
            result.onSuccess { count ->
                if (!silent || count > 0) {
                    _syncMessage.value = if (count > 0) {
                        "Synced $count offline run${if (count == 1) "" else "s"} to Global Leaderboard"
                    } else {
                        "All local scores are already synced"
                    }
                }
            }.onFailure { err ->
                if (!silent) {
                    _syncMessage.value = err.localizedMessage ?: "Sync failed — will retry when online"
                }
            }
        }
    }

    fun clearSyncMessage() {
        _syncMessage.value = null
    }

    private companion object {
        const val TAG = "LeaderboardVM"
        const val STOP_TIMEOUT_MILLIS = 5000L
    }
}
