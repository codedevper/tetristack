package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.game.BOARD_HEIGHT
import com.example.game.BOARD_WIDTH
import com.example.game.TetrisEngine
import com.example.game.TetrisState
import com.example.game.TetrominoShapes
import com.example.game.TetrominoType
import com.example.ui.theme.AmberGold
import com.example.ui.theme.EmeraldNeon
import com.example.ui.theme.ObsidianBorder
import com.example.ui.theme.ObsidianElevated
import com.example.ui.theme.ObsidianNight
import com.example.ui.theme.ObsidianSurface
import kotlin.math.abs

@Composable
fun TetrisBoardCanvas(
    state: TetrisState,
    showGhost: Boolean,
    onTapRotate: () -> Unit,
    onMoveLeft: () -> Unit,
    onMoveRight: () -> Unit,
    onSoftDrop: () -> Unit,
    onHardDrop: () -> Unit,
    modifier: Modifier = Modifier
) {
    val gridColor = ObsidianBorder.copy(alpha = 0.35f)
    val boardBg = ObsidianNight
    val frameBorder = ObsidianBorder
    val ghostY = remember(state.board, state.activePiece, showGhost) {
        if (showGhost) TetrisEngine.ghostY(state) else null
    }

    var accumDx by remember { mutableFloatStateOf(0f) }
    var accumDy by remember { mutableFloatStateOf(0f) }
    var hardDroppedInDrag by remember { mutableFloatStateOf(0f) }

    Box(
        modifier = modifier
            .aspectRatio(BOARD_WIDTH.toFloat() / BOARD_HEIGHT.toFloat())
            .clip(RoundedCornerShape(14.dp))
            .background(boardBg)
            .border(1.5.dp, frameBorder, RoundedCornerShape(14.dp))
            .testTag("tetris_board_canvas")
            .pointerInput(state.paused, state.isFinished) {
                detectTapGestures(
                    onTap = {
                        if (!state.paused && !state.isFinished) {
                            onTapRotate()
                        }
                    }
                )
            }
            .pointerInput(state.paused, state.isFinished) {
                val stepPx = (size.width / BOARD_WIDTH.toFloat()).coerceAtLeast(24f)
                detectDragGestures(
                    onDragStart = {
                        accumDx = 0f
                        accumDy = 0f
                        hardDroppedInDrag = 0f
                    },
                    onDrag = { change, dragAmount ->
                        if (state.paused || state.isFinished) return@detectDragGestures
                        change.consume()
                        accumDx += dragAmount.x
                        accumDy += dragAmount.y

                        while (accumDx >= stepPx) {
                            onMoveRight()
                            accumDx -= stepPx
                        }
                        while (accumDx <= -stepPx) {
                            onMoveLeft()
                            accumDx += stepPx
                        }

                        if (dragAmount.y > stepPx * 1.4f && hardDroppedInDrag == 0f) {
                            hardDroppedInDrag = 1f
                            onHardDrop()
                            accumDy = 0f
                        } else if (hardDroppedInDrag == 0f && accumDy >= stepPx * 0.85f) {
                            if (abs(accumDy) > abs(accumDx)) {
                                onSoftDrop()
                            }
                            accumDy -= stepPx * 0.85f
                        }
                    }
                )
            }
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val cellW = size.width / BOARD_WIDTH
            val cellH = size.height / BOARD_HEIGHT

            // Draw subtle arcade grid lines
            for (c in 1 until BOARD_WIDTH) {
                val x = c * cellW
                drawLine(
                    color = gridColor,
                    start = Offset(x, 0f),
                    end = Offset(x, size.height),
                    strokeWidth = 1f
                )
            }
            for (r in 1 until BOARD_HEIGHT) {
                val y = r * cellH
                drawLine(
                    color = gridColor,
                    start = Offset(0f, y),
                    end = Offset(size.width, y),
                    strokeWidth = 1f
                )
            }

            // Draw locked board cells
            for (r in 0 until BOARD_HEIGHT) {
                val row = state.board[r]
                for (c in 0 until BOARD_WIDTH) {
                    val cellId = row[c]
                    if (cellId != 0) {
                        val color = TetrominoType.fromCellId(cellId)?.color ?: Color.Cyan
                        drawTetrominoBlock(
                            col = c,
                            row = r,
                            cellW = cellW,
                            cellH = cellH,
                            baseColor = color,
                            isGhost = false
                        )
                    }
                }
            }

            // Draw ghost piece
            val active = state.activePiece
            if (active != null && ghostY != null && ghostY != active.y) {
                val ghostPiece = active.copy(y = ghostY)
                for (cell in ghostPiece.worldCells()) {
                    if (cell.y in 0 until BOARD_HEIGHT && cell.x in 0 until BOARD_WIDTH) {
                        drawTetrominoBlock(
                            col = cell.x,
                            row = cell.y,
                            cellW = cellW,
                            cellH = cellH,
                            baseColor = active.type.color,
                            isGhost = true
                        )
                    }
                }
            }

            // Draw active falling piece
            if (active != null) {
                for (cell in active.worldCells()) {
                    if (cell.y in 0 until BOARD_HEIGHT && cell.x in 0 until BOARD_WIDTH) {
                        drawTetrominoBlock(
                            col = cell.x,
                            row = cell.y,
                            cellW = cellW,
                            cellH = cellH,
                            baseColor = active.type.color,
                            isGhost = false,
                            isActive = true
                        )
                    }
                }
            }
        }
    }
}

private fun DrawScope.drawTetrominoBlock(
    col: Int,
    row: Int,
    cellW: Float,
    cellH: Float,
    baseColor: Color,
    isGhost: Boolean,
    isActive: Boolean = false
) {
    val inset = (cellW * 0.06f).coerceAtLeast(1.5f)
    val left = col * cellW + inset
    val top = row * cellH + inset
    val w = (cellW - inset * 2f).coerceAtLeast(2f)
    val h = (cellH - inset * 2f).coerceAtLeast(2f)
    val corner = CornerRadius(w * 0.22f, w * 0.22f)

    if (isGhost) {
        drawRoundRect(
            color = baseColor.copy(alpha = 0.14f),
            topLeft = Offset(left, top),
            size = Size(w, h),
            cornerRadius = corner
        )
        drawRoundRect(
            color = baseColor.copy(alpha = 0.65f),
            topLeft = Offset(left, top),
            size = Size(w, h),
            cornerRadius = corner,
            style = Stroke(width = 2f)
        )
        return
    }

    // Outer neon glow for active piece
    if (isActive) {
        drawRoundRect(
            color = baseColor.copy(alpha = 0.28f),
            topLeft = Offset(left - inset * 0.7f, top - inset * 0.7f),
            size = Size(w + inset * 1.4f, h + inset * 1.4f),
            cornerRadius = corner
        )
    }

    // Main saturated fill
    drawRoundRect(
        color = baseColor,
        topLeft = Offset(left, top),
        size = Size(w, h),
        cornerRadius = corner
    )

    // Top-left bevel highlight
    drawRoundRect(
        color = Color.White.copy(alpha = 0.34f),
        topLeft = Offset(left + w * 0.12f, top + h * 0.1f),
        size = Size(w * 0.76f, h * 0.24f),
        cornerRadius = CornerRadius(w * 0.1f, w * 0.1f)
    )

    // Inner core depth
    drawRoundRect(
        color = Color.Black.copy(alpha = 0.18f),
        topLeft = Offset(left + w * 0.16f, top + h * 0.42f),
        size = Size(w * 0.68f, h * 0.44f),
        cornerRadius = CornerRadius(w * 0.12f, w * 0.12f)
    )
}

@Composable
fun MiniPiecePreview(
    type: TetrominoType?,
    modifier: Modifier = Modifier,
    dimmed: Boolean = false
) {
    Canvas(modifier = modifier) {
        if (type == null) return@Canvas
        val offsets = TetrominoShapes.cells(type, 0)
        val minX = offsets.minOf { it.x }
        val maxX = offsets.maxOf { it.x }
        val minY = offsets.minOf { it.y }
        val maxY = offsets.maxOf { it.y }
        val cols = (maxX - minX + 1).coerceAtLeast(1)
        val rows = (maxY - minY + 1).coerceAtLeast(1)

        val cellSize = minOf(size.width / 4.2f, size.height / 3.2f)
        val totalW = cols * cellSize
        val totalH = rows * cellSize
        val startX = (size.width - totalW) / 2f
        val startY = (size.height - totalH) / 2f
        val drawColor = if (dimmed) type.color.copy(alpha = 0.35f) else type.color

        for (cell in offsets) {
            val left = startX + (cell.x - minX) * cellSize + cellSize * 0.08f
            val top = startY + (cell.y - minY) * cellSize + cellSize * 0.08f
            val side = cellSize * 0.84f
            drawRoundRect(
                color = drawColor,
                topLeft = Offset(left, top),
                size = Size(side, side),
                cornerRadius = CornerRadius(side * 0.22f, side * 0.22f)
            )
            drawRoundRect(
                color = Color.White.copy(alpha = if (dimmed) 0.15f else 0.32f),
                topLeft = Offset(left + side * 0.14f, top + side * 0.12f),
                size = Size(side * 0.72f, side * 0.22f),
                cornerRadius = CornerRadius(side * 0.1f, side * 0.1f)
            )
        }
    }
}

@Composable
fun ArcadeStatusPill(
    isOnline: Boolean,
    pendingSyncCount: Int,
    modifier: Modifier = Modifier
) {
    val accent = if (isOnline) EmeraldNeon else AmberGold
    Surface(
        modifier = modifier.testTag("network_status_pill"),
        shape = RoundedCornerShape(999.dp),
        color = ObsidianElevated,
        border = androidx.compose.foundation.BorderStroke(1.dp, accent.copy(alpha = 0.45f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(accent)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Icon(
                imageVector = if (isOnline) Icons.Default.CloudDone else Icons.Default.CloudOff,
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(14.dp)
            )
            Spacer(modifier = Modifier.width(5.dp))
            Text(
                text = buildString {
                    append(
                        if (isOnline) stringResource(R.string.status_online)
                        else stringResource(R.string.status_offline)
                    )
                    if (pendingSyncCount > 0) {
                        append(" • $pendingSyncCount queued")
                    }
                },
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurface,
                fontWeight = FontWeight.Bold
            )
        }
    }
}
