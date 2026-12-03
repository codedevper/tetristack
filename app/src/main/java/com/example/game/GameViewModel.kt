package com.example.game

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.LocalScoreDao
import com.example.data.local.LocalScoreEntity
import com.example.data.local.SavedGameStore
import com.example.util.NetworkMonitor
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.UUID

sealed interface SyncBadgeState {
    data object Idle : SyncBadgeState
    data object SavedOffline : SyncBadgeState
    data object SyncedCloud : SyncBadgeState
}

class GameViewModel(
    private val localDao: LocalScoreDao,
    private val savedGameStore: SavedGameStore,
    networkMonitor: NetworkMonitor,
    private val onScoreCompleted: (suspend (LocalScoreEntity) -> Result<Int>)? = null
) : ViewModel() {

    private val _gameState = MutableStateFlow(TetrisEngine.newGame(GameMode.MARATHON))
    val gameState: StateFlow<TetrisState> = _gameState.asStateFlow()

    private val _hasStartedFirstGame = MutableStateFlow(false)
    val hasStartedFirstGame: StateFlow<Boolean> = _hasStartedFirstGame.asStateFlow()

    private val _lastRunSyncState = MutableStateFlow<SyncBadgeState>(SyncBadgeState.Idle)
    val lastRunSyncState: StateFlow<SyncBadgeState> = _lastRunSyncState.asStateFlow()

    private val _isNewPersonalBest = MutableStateFlow(false)
    val isNewPersonalBest: StateFlow<Boolean> = _isNewPersonalBest.asStateFlow()

    val isOnline: StateFlow<Boolean> = networkMonitor.isOnline

    val bestLocalScore: StateFlow<Int> = localDao.observeBestScore()
        .map { it ?: 0 }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), 0)

    val localScores: StateFlow<List<LocalScoreEntity>> = localDao.observeRecentScores()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val pendingSyncCount: StateFlow<Int> = localDao.observePendingSyncCount()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), 0)

    val hapticsEnabled: StateFlow<Boolean> = savedGameStore.hapticsEnabled
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), true)

    val ghostEnabled: StateFlow<Boolean> = savedGameStore.ghostEnabled
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), true)

    val hasSavedSnapshot: StateFlow<Boolean> = savedGameStore.savedGameSnapshot
        .map { !it.isNullOrBlank() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), false)

    private var gravityJob: Job? = null
    private var timerJob: Job? = null
    private var scoreRecordedForCurrentGame = false

    init {
        viewModelScope.launch {
            val saved = savedGameStore.savedGameSnapshot.firstOrNull()
            val restored = TetrisEngine.deserialize(saved)
            if (restored != null) {
                _gameState.value = restored
                _hasStartedFirstGame.value = true
            } else {
                _gameState.value = TetrisEngine.newGame(GameMode.MARATHON).copy(paused = true)
            }
        }
    }

    fun startNewGame(mode: GameMode) {
        scoreRecordedForCurrentGame = false
        _lastRunSyncState.value = SyncBadgeState.Idle
        _isNewPersonalBest.value = false
        _hasStartedFirstGame.value = true
        _gameState.value = TetrisEngine.newGame(mode).copy(paused = false)
        viewModelScope.launch { savedGameStore.saveGameSnapshot(null) }
        startLoops()
    }

    fun resumeGame() {
        val current = _gameState.value
        if (current.isFinished) return
        _hasStartedFirstGame.value = true
        _gameState.value = current.copy(paused = false)
        startLoops()
    }

    fun pauseGame(persistSnapshot: Boolean = true) {
        stopLoops()
        val current = _gameState.value
        if (!current.isFinished && !current.paused) {
            val pausedState = current.copy(paused = true)
            _gameState.value = pausedState
            if (persistSnapshot && _hasStartedFirstGame.value) {
                viewModelScope.launch {
                    savedGameStore.saveGameSnapshot(TetrisEngine.serialize(pausedState))
                }
            }
        }
    }

    fun togglePause() {
        val current = _gameState.value
        if (current.isFinished) return
        if (current.paused) resumeGame() else pauseGame(persistSnapshot = true)
    }

    fun moveLeft() {
        _gameState.value = TetrisEngine.moveHorizontal(_gameState.value, -1)
    }

    fun moveRight() {
        _gameState.value = TetrisEngine.moveHorizontal(_gameState.value, 1)
    }

    fun rotateClockwise() {
        _gameState.value = TetrisEngine.rotate(_gameState.value, clockwise = true)
    }

    fun rotateCounterClockwise() {
        _gameState.value = TetrisEngine.rotate(_gameState.value, clockwise = false)
    }

    fun softDrop() {
        val (updated, _) = TetrisEngine.softDrop(_gameState.value)
        applyUpdatedState(updated)
    }

    fun hardDrop() {
        val updated = TetrisEngine.hardDrop(_gameState.value)
        applyUpdatedState(updated)
    }

    fun holdPiece() {
        _gameState.value = TetrisEngine.hold(_gameState.value)
    }

    fun toggleHaptics() {
        viewModelScope.launch {
            savedGameStore.setHapticsEnabled(!hapticsEnabled.value)
        }
    }

    fun toggleGhost() {
        viewModelScope.launch {
            savedGameStore.setGhostEnabled(!ghostEnabled.value)
        }
    }

    fun deleteLocalScore(id: String) {
        viewModelScope.launch {
            localDao.deleteScoreById(id)
        }
    }

    private fun startLoops() {
        stopLoops()
        gravityJob = viewModelScope.launch {
            while (isActive) {
                val state = _gameState.value
                if (state.paused || state.isFinished) break
                delay(TetrisEngine.dropIntervalMillis(state.level))
                val latest = _gameState.value
                if (latest.paused || latest.isFinished) break
                val (nextState, _) = TetrisEngine.gravityTick(latest)
                applyUpdatedState(nextState)
            }
        }
        timerJob = viewModelScope.launch {
            while (isActive) {
                delay(1000L)
                val latest = _gameState.value
                if (latest.paused || latest.isFinished) break
                _gameState.value = latest.copy(elapsedSeconds = latest.elapsedSeconds + 1)
            }
        }
    }

    private fun stopLoops() {
        gravityJob?.cancel()
        gravityJob = null
        timerJob?.cancel()
        timerJob = null
    }

    private fun applyUpdatedState(updated: TetrisState) {
        _gameState.value = updated
        if (updated.isFinished) {
            stopLoops()
            handleGameFinished(updated)
        }
    }

    private fun handleGameFinished(finalState: TetrisState) {
        if (scoreRecordedForCurrentGame) return
        scoreRecordedForCurrentGame = true

        val prevBest = bestLocalScore.value
        _isNewPersonalBest.value = finalState.score > prevBest && finalState.score > 0

        val timestamp = System.currentTimeMillis()
        val shortId = UUID.randomUUID().toString().replace("-", "").take(8)
        val entity = LocalScoreEntity(
            id = "run_${timestamp}_$shortId",
            score = finalState.score.coerceIn(0, 10_000_000),
            lines = finalState.lines.coerceIn(0, 100_000),
            level = finalState.level.coerceIn(1, 99),
            durationSec = finalState.elapsedSeconds.coerceIn(0, 86_400),
            mode = finalState.mode.wireValue,
            playedAtMillis = timestamp,
            syncedToCloud = false
        )

        viewModelScope.launch {
            savedGameStore.saveGameSnapshot(null)
            localDao.insertScore(entity)
            if (onScoreCompleted != null && isOnline.value) {
                val result = onScoreCompleted.invoke(entity)
                _lastRunSyncState.value = if (result.isSuccess) {
                    SyncBadgeState.SyncedCloud
                } else {
                    SyncBadgeState.SavedOffline
                }
            } else {
                _lastRunSyncState.value = SyncBadgeState.SavedOffline
            }
        }
    }

    override fun onCleared() {
        stopLoops()
        val current = _gameState.value
        if (!current.isFinished && _hasStartedFirstGame.value) {
            val serialized = TetrisEngine.serialize(current.copy(paused = true))
            // Best-effort non-blocking save handled on pauseGame
            if (serialized != null) {
                kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.IO).launch {
                    savedGameStore.saveGameSnapshot(serialized)
                }
            }
        }
        super.onCleared()
    }
}
