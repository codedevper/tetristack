package com.example.game

import kotlin.math.max
import kotlin.random.Random

const val BOARD_WIDTH = 10
const val BOARD_HEIGHT = 20
const val SPRINT_TARGET_LINES = 40

enum class GameMode(val wireValue: String, val label: String) {
    MARATHON("MARATHON", "Marathon"),
    SPRINT("SPRINT", "40-Line Sprint");

    companion object {
        fun fromWire(raw: String?): GameMode =
            entries.firstOrNull { it.wireValue == raw } ?: MARATHON
    }
}

data class ActivePiece(
    val type: TetrominoType,
    val x: Int,
    val y: Int,
    val rotation: Int = 0
) {
    fun worldCells(): List<CellOffset> =
        TetrominoShapes.cells(type, rotation).map { CellOffset(x + it.x, y + it.y) }
}

data class TetrisState(
    val board: List<List<Int>> = List(BOARD_HEIGHT) { List(BOARD_WIDTH) { 0 } },
    val activePiece: ActivePiece? = null,
    val holdPiece: TetrominoType? = null,
    val holdUsedThisTurn: Boolean = false,
    val nextQueue: List<TetrominoType> = emptyList(),
    val bag: List<TetrominoType> = emptyList(),
    val score: Int = 0,
    val lines: Int = 0,
    val level: Int = 1,
    val combo: Int = -1,
    val backToBack: Boolean = false,
    val mode: GameMode = GameMode.MARATHON,
    val paused: Boolean = false,
    val gameOver: Boolean = false,
    val victory: Boolean = false,
    val elapsedSeconds: Int = 0,
    val lastBanner: String? = null,
    val lockedTicks: Int = 0
) {
    val isFinished: Boolean get() = gameOver || victory
}

object TetrisEngine {

    fun newGame(mode: GameMode, random: Random = Random.Default): TetrisState {
        val initialBag = shuffledBag(random)
        val queue = initialBag.take(4)
        val remainingBag = initialBag.drop(4)
        val first = queue.first()
        val next = queue.drop(1)
        val spawned = ActivePiece(type = first, x = 3, y = 0, rotation = 0)
        return ensureQueueAndBag(
            TetrisState(
                board = List(BOARD_HEIGHT) { List(BOARD_WIDTH) { 0 } },
                activePiece = spawned,
                nextQueue = next,
                bag = remainingBag,
                mode = mode
            ),
            random
        )
    }

    fun dropIntervalMillis(level: Int): Long {
        // Guideline-inspired responsive curve: 750ms at Lv1 down to 75ms at Lv15+
        val clamped = level.coerceIn(1, 20)
        return max(75L, 800L - (clamped - 1) * 48L)
    }

    fun ghostY(state: TetrisState): Int? {
        val piece = state.activePiece ?: return null
        var testY = piece.y
        while (canPlace(state.board, piece.copy(y = testY + 1))) {
            testY++
        }
        return testY
    }

    fun moveHorizontal(state: TetrisState, dx: Int): TetrisState {
        if (state.paused || state.isFinished) return state
        val piece = state.activePiece ?: return state
        val candidate = piece.copy(x = piece.x + dx)
        return if (canPlace(state.board, candidate)) {
            state.copy(activePiece = candidate)
        } else {
            state
        }
    }

    fun rotate(state: TetrisState, clockwise: Boolean): TetrisState {
        if (state.paused || state.isFinished) return state
        val piece = state.activePiece ?: return state
        val delta = if (clockwise) 1 else 3
        val targetRot = (piece.rotation + delta) % 4
        val kicks = TetrominoShapes.kicks(piece.type, piece.rotation, targetRot)
        for (kick in kicks) {
            val candidate = piece.copy(
                x = piece.x + kick.x,
                y = piece.y + kick.y,
                rotation = targetRot
            )
            if (canPlace(state.board, candidate)) {
                return state.copy(activePiece = candidate)
            }
        }
        return state
    }

    fun softDrop(state: TetrisState, random: Random = Random.Default): Pair<TetrisState, Boolean> {
        if (state.paused || state.isFinished) return state to false
        val piece = state.activePiece ?: return state to false
        val candidate = piece.copy(y = piece.y + 1)
        return if (canPlace(state.board, candidate)) {
            state.copy(activePiece = candidate, score = state.score + 1) to false
        } else {
            lockAndSpawn(state, random) to true
        }
    }

    fun gravityTick(state: TetrisState, random: Random = Random.Default): Pair<TetrisState, Boolean> {
        if (state.paused || state.isFinished) return state to false
        val piece = state.activePiece ?: return state to false
        val candidate = piece.copy(y = piece.y + 1)
        return if (canPlace(state.board, candidate)) {
            state.copy(activePiece = candidate) to false
        } else {
            lockAndSpawn(state, random) to true
        }
    }

    fun hardDrop(state: TetrisState, random: Random = Random.Default): TetrisState {
        if (state.paused || state.isFinished) return state
        val piece = state.activePiece ?: return state
        val targetY = ghostY(state) ?: piece.y
        val droppedRows = (targetY - piece.y).coerceAtLeast(0)
        val landed = piece.copy(y = targetY)
        return lockAndSpawn(
            state.copy(
                activePiece = landed,
                score = state.score + droppedRows * 2
            ),
            random
        )
    }

    fun hold(state: TetrisState, random: Random = Random.Default): TetrisState {
        if (state.paused || state.isFinished || state.holdUsedThisTurn) return state
        val current = state.activePiece ?: return state
        val previousHold = state.holdPiece
        return if (previousHold == null) {
            val nextQueue = state.nextQueue
            val nextType = nextQueue.firstOrNull() ?: return state
            val spawned = ActivePiece(type = nextType, x = 3, y = 0, rotation = 0)
            val updated = ensureQueueAndBag(
                state.copy(
                    activePiece = spawned,
                    holdPiece = current.type,
                    holdUsedThisTurn = true,
                    nextQueue = nextQueue.drop(1)
                ),
                random
            )
            if (!canPlace(updated.board, spawned)) {
                updated.copy(gameOver = true)
            } else {
                updated
            }
        } else {
            val swapped = ActivePiece(type = previousHold, x = 3, y = 0, rotation = 0)
            if (!canPlace(state.board, swapped)) {
                state.copy(gameOver = true)
            } else {
                state.copy(
                    activePiece = swapped,
                    holdPiece = current.type,
                    holdUsedThisTurn = true
                )
            }
        }
    }

    private fun lockAndSpawn(state: TetrisState, random: Random): TetrisState {
        val piece = state.activePiece ?: return state
        val mutableBoard = state.board.map { it.toMutableList() }.toMutableList()
        for (cell in piece.worldCells()) {
            if (cell.y in 0 until BOARD_HEIGHT && cell.x in 0 until BOARD_WIDTH) {
                mutableBoard[cell.y][cell.x] = piece.type.cellId
            }
        }

        // Clear full rows
        val remainingRows = mutableBoard.filter { row -> row.any { it == 0 } }
        val clearedCount = BOARD_HEIGHT - remainingRows.size
        val emptyRows = List(clearedCount) { MutableList(BOARD_WIDTH) { 0 } }
        val newBoard = (emptyRows + remainingRows).map { it.toList() }

        val newLines = state.lines + clearedCount
        val newLevel = if (state.mode == GameMode.MARATHON) {
            (newLines / 10) + 1
        } else {
            (newLines / 10) + 1
        }

        var bonusPoints = 0
        var newCombo = state.combo
        var newBackToBack = state.backToBack
        var banner: String? = null

        if (clearedCount > 0) {
            newCombo += 1
            val base = when (clearedCount) {
                1 -> 100
                2 -> 300
                3 -> 500
                else -> 800
            } * state.level

            val isTetris = clearedCount >= 4
            val b2bMultiplier = if (isTetris && state.backToBack) 1.5 else 1.0
            val comboBonus = if (newCombo > 0) 50 * newCombo * state.level else 0
            bonusPoints = (base * b2bMultiplier).toInt() + comboBonus
            newBackToBack = isTetris

            banner = when {
                isTetris && state.backToBack -> "B2B TETRIS! +$bonusPoints"
                isTetris -> "TETRIS! +$bonusPoints"
                clearedCount == 3 -> "TRIPLE! +$bonusPoints"
                clearedCount == 2 -> "DOUBLE! +$bonusPoints"
                newCombo > 1 -> "COMBO x$newCombo +$bonusPoints"
                else -> "+$bonusPoints"
            }
        } else {
            newCombo = -1
        }

        val updatedScore = state.score + bonusPoints

        // Check Sprint victory
        if (state.mode == GameMode.SPRINT && newLines >= SPRINT_TARGET_LINES) {
            val speedBonus = max(0, (300 - state.elapsedSeconds) * 20)
            return state.copy(
                board = newBoard,
                activePiece = null,
                score = updatedScore + speedBonus,
                lines = newLines,
                level = newLevel,
                combo = newCombo,
                backToBack = newBackToBack,
                victory = true,
                lastBanner = "40 LINES! +$speedBonus SPEED"
            )
        }

        val nextType = state.nextQueue.firstOrNull() ?: shuffledBag(random).first()
        val nextPiece = ActivePiece(type = nextType, x = 3, y = 0, rotation = 0)
        val afterQueue = ensureQueueAndBag(
            state.copy(
                board = newBoard,
                activePiece = nextPiece,
                holdUsedThisTurn = false,
                nextQueue = state.nextQueue.drop(1),
                score = updatedScore,
                lines = newLines,
                level = newLevel,
                combo = newCombo,
                backToBack = newBackToBack,
                lastBanner = banner ?: state.lastBanner
            ),
            random
        )

        return if (!canPlace(afterQueue.board, nextPiece)) {
            afterQueue.copy(gameOver = true)
        } else {
            afterQueue
        }
    }

    fun canPlace(board: List<List<Int>>, piece: ActivePiece): Boolean {
        for (cell in piece.worldCells()) {
            if (cell.x < 0 || cell.x >= BOARD_WIDTH || cell.y < 0 || cell.y >= BOARD_HEIGHT) {
                return false
            }
            if (board[cell.y][cell.x] != 0) {
                return false
            }
        }
        return true
    }

    private fun ensureQueueAndBag(state: TetrisState, random: Random): TetrisState {
        var queue = state.nextQueue
        var bag = state.bag
        while (queue.size < 4) {
            if (bag.isEmpty()) {
                bag = shuffledBag(random)
            }
            queue = queue + bag.first()
            bag = bag.drop(1)
        }
        return state.copy(nextQueue = queue, bag = bag)
    }

    private fun shuffledBag(random: Random): List<TetrominoType> =
        TetrominoType.entries.shuffled(random)

    fun serialize(state: TetrisState): String? {
        if (state.isFinished || state.activePiece == null) return null
        val boardStr = state.board.joinToString(";") { row -> row.joinToString(",") }
        val active = state.activePiece
        val activeStr = "${active.type.cellId},${active.x},${active.y},${active.rotation}"
        val holdStr = state.holdPiece?.cellId?.toString() ?: "0"
        val nextStr = state.nextQueue.joinToString(",") { it.cellId.toString() }
        val bagStr = state.bag.joinToString(",") { it.cellId.toString() }
        return listOf(
            boardStr,
            activeStr,
            holdStr,
            if (state.holdUsedThisTurn) "1" else "0",
            nextStr,
            bagStr,
            state.score.toString(),
            state.lines.toString(),
            state.level.toString(),
            state.combo.toString(),
            if (state.backToBack) "1" else "0",
            state.mode.wireValue,
            state.elapsedSeconds.toString()
        ).joinToString("|")
    }

    fun deserialize(raw: String?): TetrisState? {
        if (raw.isNullOrBlank()) return null
        return try {
            val parts = raw.split("|")
            if (parts.size < 13) return null
            val rows = parts[0].split(";").map { rowStr ->
                rowStr.split(",").map { it.toInt() }
            }
            if (rows.size != BOARD_HEIGHT || rows.any { it.size != BOARD_WIDTH }) return null
            val activeParts = parts[1].split(",").map { it.toInt() }
            val activeType = TetrominoType.fromCellId(activeParts[0]) ?: return null
            val active = ActivePiece(activeType, activeParts[1], activeParts[2], activeParts[3])
            val holdType = TetrominoType.fromCellId(parts[2].toInt())
            val holdUsed = parts[3] == "1"
            val nextQueue = parts[4].split(",").mapNotNull { TetrominoType.fromCellId(it.toIntOrNull() ?: 0) }
            val bag = parts[5].split(",").filter { it.isNotBlank() }
                .mapNotNull { TetrominoType.fromCellId(it.toIntOrNull() ?: 0) }
            TetrisState(
                board = rows,
                activePiece = active,
                holdPiece = holdType,
                holdUsedThisTurn = holdUsed,
                nextQueue = nextQueue,
                bag = bag,
                score = parts[6].toInt(),
                lines = parts[7].toInt(),
                level = parts[8].toInt().coerceAtLeast(1),
                combo = parts[9].toInt(),
                backToBack = parts[10] == "1",
                mode = GameMode.fromWire(parts[11]),
                paused = true,
                elapsedSeconds = parts[12].toInt().coerceAtLeast(0)
            )
        } catch (_: Exception) {
            null
        }
    }
}
