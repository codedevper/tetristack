package com.example

import com.example.game.ActivePiece
import com.example.game.BOARD_HEIGHT
import com.example.game.BOARD_WIDTH
import com.example.game.GameMode
import com.example.game.SPRINT_TARGET_LINES
import com.example.game.TetrisEngine
import com.example.game.TetrominoType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TetrisEngineTest {

    @Test
    fun newGame_initializesEmptyBoardAndQueue() {
        val state = TetrisEngine.newGame(GameMode.MARATHON)
        assertEquals(BOARD_HEIGHT, state.board.size)
        assertEquals(BOARD_WIDTH, state.board.first().size)
        assertNotNull(state.activePiece)
        assertTrue(state.nextQueue.size >= 3)
        assertFalse(state.gameOver)
        assertFalse(state.victory)
    }

    @Test
    fun hardDrop_clearsFullBottomRowAndAwardsScore() {
        val base = TetrisEngine.newGame(GameMode.MARATHON)
        val boardWithRow = base.board.toMutableList()
        // Leave columns 0..3 open for horizontal I piece at bottom
        boardWithRow[BOARD_HEIGHT - 1] = List(BOARD_WIDTH) { col -> if (col < 4) 0 else 2 }
        val prepared = base.copy(
            board = boardWithRow,
            activePiece = ActivePiece(type = TetrominoType.I, x = 0, y = 0, rotation = 0)
        )

        val result = TetrisEngine.hardDrop(prepared)
        assertEquals(1, result.lines)
        assertTrue(result.score > 100)
        assertTrue(result.board[BOARD_HEIGHT - 1].all { it == 0 })
    }

    @Test
    fun sprintMode_triggersVictoryAt40Lines() {
        val base = TetrisEngine.newGame(GameMode.SPRINT).copy(lines = SPRINT_TARGET_LINES - 1)
        val boardWithRow = base.board.toMutableList()
        boardWithRow[BOARD_HEIGHT - 1] = List(BOARD_WIDTH) { col -> if (col < 4) 0 else 3 }
        val prepared = base.copy(
            board = boardWithRow,
            activePiece = ActivePiece(type = TetrominoType.I, x = 0, y = 0, rotation = 0)
        )

        val result = TetrisEngine.hardDrop(prepared)
        assertTrue(result.victory)
        assertTrue(result.isFinished)
        assertEquals(SPRINT_TARGET_LINES, result.lines)
    }

    @Test
    fun serializeAndDeserialize_roundTripsStateCleanly() {
        val original = TetrisEngine.newGame(GameMode.MARATHON).copy(
            score = 2450,
            lines = 14,
            level = 2,
            holdPiece = TetrominoType.T,
            elapsedSeconds = 95
        )
        val raw = TetrisEngine.serialize(original)
        assertNotNull(raw)
        val restored = TetrisEngine.deserialize(raw)
        assertNotNull(restored)
        assertEquals(2450, restored!!.score)
        assertEquals(14, restored.lines)
        assertEquals(2, restored.level)
        assertEquals(TetrominoType.T, restored.holdPiece)
        assertEquals(95, restored.elapsedSeconds)
        assertTrue(restored.paused)
    }
}
