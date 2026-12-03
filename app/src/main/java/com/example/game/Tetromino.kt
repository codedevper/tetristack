package com.example.game

import androidx.compose.ui.graphics.Color
import com.example.ui.theme.PieceI
import com.example.ui.theme.PieceJ
import com.example.ui.theme.PieceL
import com.example.ui.theme.PieceO
import com.example.ui.theme.PieceS
import com.example.ui.theme.PieceT
import com.example.ui.theme.PieceZ

data class CellOffset(val x: Int, val y: Int)

enum class TetrominoType(val cellId: Int, val color: Color) {
    I(1, PieceI),
    O(2, PieceO),
    T(3, PieceT),
    S(4, PieceS),
    Z(5, PieceZ),
    J(6, PieceJ),
    L(7, PieceL);

    companion object {
        fun fromCellId(id: Int): TetrominoType? = entries.firstOrNull { it.cellId == id }
    }
}

object TetrominoShapes {
    // 4x4 bounding-box coordinates for rotations 0, 1, 2, 3 (SRS standard)
    private val shapes: Map<TetrominoType, List<List<CellOffset>>> = mapOf(
        TetrominoType.I to listOf(
            listOf(CellOffset(0, 1), CellOffset(1, 1), CellOffset(2, 1), CellOffset(3, 1)),
            listOf(CellOffset(2, 0), CellOffset(2, 1), CellOffset(2, 2), CellOffset(2, 3)),
            listOf(CellOffset(0, 2), CellOffset(1, 2), CellOffset(2, 2), CellOffset(3, 2)),
            listOf(CellOffset(1, 0), CellOffset(1, 1), CellOffset(1, 2), CellOffset(1, 3))
        ),
        TetrominoType.O to listOf(
            listOf(CellOffset(1, 0), CellOffset(2, 0), CellOffset(1, 1), CellOffset(2, 1)),
            listOf(CellOffset(1, 0), CellOffset(2, 0), CellOffset(1, 1), CellOffset(2, 1)),
            listOf(CellOffset(1, 0), CellOffset(2, 0), CellOffset(1, 1), CellOffset(2, 1)),
            listOf(CellOffset(1, 0), CellOffset(2, 0), CellOffset(1, 1), CellOffset(2, 1))
        ),
        TetrominoType.T to listOf(
            listOf(CellOffset(1, 0), CellOffset(0, 1), CellOffset(1, 1), CellOffset(2, 1)),
            listOf(CellOffset(1, 0), CellOffset(1, 1), CellOffset(2, 1), CellOffset(1, 2)),
            listOf(CellOffset(0, 1), CellOffset(1, 1), CellOffset(2, 1), CellOffset(1, 2)),
            listOf(CellOffset(1, 0), CellOffset(0, 1), CellOffset(1, 1), CellOffset(1, 2))
        ),
        TetrominoType.S to listOf(
            listOf(CellOffset(1, 0), CellOffset(2, 0), CellOffset(0, 1), CellOffset(1, 1)),
            listOf(CellOffset(1, 0), CellOffset(1, 1), CellOffset(2, 1), CellOffset(2, 2)),
            listOf(CellOffset(1, 1), CellOffset(2, 1), CellOffset(0, 2), CellOffset(1, 2)),
            listOf(CellOffset(0, 0), CellOffset(0, 1), CellOffset(1, 1), CellOffset(1, 2))
        ),
        TetrominoType.Z to listOf(
            listOf(CellOffset(0, 0), CellOffset(1, 0), CellOffset(1, 1), CellOffset(2, 1)),
            listOf(CellOffset(2, 0), CellOffset(1, 1), CellOffset(2, 1), CellOffset(1, 2)),
            listOf(CellOffset(0, 1), CellOffset(1, 1), CellOffset(1, 2), CellOffset(2, 2)),
            listOf(CellOffset(1, 0), CellOffset(0, 1), CellOffset(1, 1), CellOffset(0, 2))
        ),
        TetrominoType.J to listOf(
            listOf(CellOffset(0, 0), CellOffset(0, 1), CellOffset(1, 1), CellOffset(2, 1)),
            listOf(CellOffset(1, 0), CellOffset(2, 0), CellOffset(1, 1), CellOffset(1, 2)),
            listOf(CellOffset(0, 1), CellOffset(1, 1), CellOffset(2, 1), CellOffset(2, 2)),
            listOf(CellOffset(1, 0), CellOffset(1, 1), CellOffset(0, 2), CellOffset(1, 2))
        ),
        TetrominoType.L to listOf(
            listOf(CellOffset(2, 0), CellOffset(0, 1), CellOffset(1, 1), CellOffset(2, 1)),
            listOf(CellOffset(1, 0), CellOffset(1, 1), CellOffset(1, 2), CellOffset(2, 2)),
            listOf(CellOffset(0, 1), CellOffset(1, 1), CellOffset(2, 1), CellOffset(0, 2)),
            listOf(CellOffset(0, 0), CellOffset(1, 0), CellOffset(1, 1), CellOffset(1, 2))
        )
    )

    // SRS Kick tables (dy inverted for screen-down +y coordinates)
    private val jlstzKicks: Map<Pair<Int, Int>, List<CellOffset>> = mapOf(
        (0 to 1) to listOf(CellOffset(0, 0), CellOffset(-1, 0), CellOffset(-1, -1), CellOffset(0, 2), CellOffset(-1, 2)),
        (1 to 0) to listOf(CellOffset(0, 0), CellOffset(1, 0), CellOffset(1, 1), CellOffset(0, -2), CellOffset(1, -2)),
        (1 to 2) to listOf(CellOffset(0, 0), CellOffset(1, 0), CellOffset(1, 1), CellOffset(0, -2), CellOffset(1, -2)),
        (2 to 1) to listOf(CellOffset(0, 0), CellOffset(-1, 0), CellOffset(-1, -1), CellOffset(0, 2), CellOffset(-1, 2)),
        (2 to 3) to listOf(CellOffset(0, 0), CellOffset(1, 0), CellOffset(1, -1), CellOffset(0, 2), CellOffset(1, 2)),
        (3 to 2) to listOf(CellOffset(0, 0), CellOffset(-1, 0), CellOffset(-1, 1), CellOffset(0, -2), CellOffset(-1, -2)),
        (3 to 0) to listOf(CellOffset(0, 0), CellOffset(-1, 0), CellOffset(-1, 1), CellOffset(0, -2), CellOffset(-1, -2)),
        (0 to 3) to listOf(CellOffset(0, 0), CellOffset(1, 0), CellOffset(1, -1), CellOffset(0, 2), CellOffset(1, 2))
    )

    private val iKicks: Map<Pair<Int, Int>, List<CellOffset>> = mapOf(
        (0 to 1) to listOf(CellOffset(0, 0), CellOffset(-2, 0), CellOffset(1, 0), CellOffset(-2, 1), CellOffset(1, -2)),
        (1 to 0) to listOf(CellOffset(0, 0), CellOffset(2, 0), CellOffset(-1, 0), CellOffset(2, -1), CellOffset(-1, 2)),
        (1 to 2) to listOf(CellOffset(0, 0), CellOffset(-1, 0), CellOffset(2, 0), CellOffset(-1, -2), CellOffset(2, 1)),
        (2 to 1) to listOf(CellOffset(0, 0), CellOffset(1, 0), CellOffset(-2, 0), CellOffset(1, 2), CellOffset(-2, -1)),
        (2 to 3) to listOf(CellOffset(0, 0), CellOffset(2, 0), CellOffset(-1, 0), CellOffset(2, -1), CellOffset(-1, 2)),
        (3 to 2) to listOf(CellOffset(0, 0), CellOffset(-2, 0), CellOffset(1, 0), CellOffset(-2, 1), CellOffset(1, -2)),
        (3 to 0) to listOf(CellOffset(0, 0), CellOffset(1, 0), CellOffset(-2, 0), CellOffset(1, 2), CellOffset(-2, -1)),
        (0 to 3) to listOf(CellOffset(0, 0), CellOffset(-1, 0), CellOffset(2, 0), CellOffset(-1, -2), CellOffset(2, 1))
    )

    fun cells(type: TetrominoType, rotation: Int): List<CellOffset> {
        val norm = ((rotation % 4) + 4) % 4
        return shapes.getValue(type)[norm]
    }

    fun kicks(type: TetrominoType, fromRotation: Int, toRotation: Int): List<CellOffset> {
        if (type == TetrominoType.O) return listOf(CellOffset(0, 0))
        val key = (((fromRotation % 4) + 4) % 4) to (((toRotation % 4) + 4) % 4)
        return if (type == TetrominoType.I) {
            iKicks[key] ?: listOf(CellOffset(0, 0))
        } else {
            jlstzKicks[key] ?: listOf(CellOffset(0, 0))
        }
    }
}
