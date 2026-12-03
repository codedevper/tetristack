package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.RotateLeft
import androidx.compose.material.icons.automirrored.filled.RotateRight
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudQueue
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.VerticalAlignBottom
import androidx.compose.material.icons.filled.Vibration
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.game.GameMode
import com.example.game.GameViewModel
import com.example.game.SPRINT_TARGET_LINES
import com.example.game.SyncBadgeState
import com.example.game.TetrisState
import com.example.ui.components.ArcadeStatusPill
import com.example.ui.components.MiniPiecePreview
import com.example.ui.components.TetrisBoardCanvas
import com.example.ui.theme.AmberGold
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.EmeraldNeon
import com.example.ui.theme.MonoMetricStyle
import com.example.ui.theme.NeonMagenta
import com.example.ui.theme.ObsidianBorder
import com.example.ui.theme.ObsidianElevated
import com.example.ui.theme.ObsidianNight
import com.example.ui.theme.ObsidianSurface
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun PlayScreen(
    viewModel: GameViewModel,
    isGuestOfflineMode: Boolean,
    onRequestSignIn: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val state by viewModel.gameState.collectAsStateWithLifecycle()
    val hasStarted by viewModel.hasStartedFirstGame.collectAsStateWithLifecycle()
    val isOnline by viewModel.isOnline.collectAsStateWithLifecycle()
    val bestScore by viewModel.bestLocalScore.collectAsStateWithLifecycle()
    val pendingCount by viewModel.pendingSyncCount.collectAsStateWithLifecycle()
    val hapticsEnabled by viewModel.hapticsEnabled.collectAsStateWithLifecycle()
    val ghostEnabled by viewModel.ghostEnabled.collectAsStateWithLifecycle()
    val syncBadge by viewModel.lastRunSyncState.collectAsStateWithLifecycle()
    val isNewBest by viewModel.isNewPersonalBest.collectAsStateWithLifecycle()

    val haptics = LocalHapticFeedback.current
    var showBanner by remember { mutableStateOf(false) }

    LaunchedEffect(state.lastBanner) {
        if (state.lastBanner != null && !state.paused && !state.isFinished) {
            showBanner = true
            delay(1300L)
            showBanner = false
        }
    }

    fun triggerHaptic(heavy: Boolean = false) {
        if (hapticsEnabled) {
            haptics.performHapticFeedback(
                if (heavy) HapticFeedbackType.LongPress else HapticFeedbackType.TextHandleMove
            )
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(ObsidianNight)
            .padding(horizontal = 10.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Optional guest offline banner
        if (isGuestOfflineMode) {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = AmberGold.copy(alpha = 0.14f),
                border = BorderStroke(1.dp, AmberGold.copy(alpha = 0.45f)),
                onClick = { onRequestSignIn?.invoke() },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 6.dp)
                    .testTag("offline_mode_banner")
            ) {
                Text(
                    text = stringResource(R.string.offline_mode_banner),
                    style = MaterialTheme.typography.labelSmall,
                    color = AmberGold,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                )
            }
        }

        // Top Arcade Header Row
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 600.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            ArcadeStatusPill(isOnline = isOnline, pendingSyncCount = pendingCount)

            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = { viewModel.toggleGhost() },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("toggle_ghost_button")
                ) {
                    Icon(
                        imageVector = if (ghostEnabled) Icons.Default.Visibility else Icons.Default.VisibilityOff,
                        contentDescription = if (ghostEnabled) "Hide ghost piece" else "Show ghost piece",
                        tint = if (ghostEnabled) ElectricCyan else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(
                    onClick = { viewModel.toggleHaptics() },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("toggle_haptics_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Vibration,
                        contentDescription = if (hapticsEnabled) "Disable haptics" else "Enable haptics",
                        tint = if (hapticsEnabled) EmeraldNeon else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(
                    onClick = { viewModel.togglePause() },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("pause_game_button")
                ) {
                    Icon(
                        imageVector = if (state.paused) Icons.Default.PlayArrow else Icons.Default.Pause,
                        contentDescription = if (state.paused) "Resume game" else "Pause game",
                        tint = MaterialTheme.colorScheme.onBackground
                    )
                }
            }
        }

        // Main Playfield + Side HUDs (Adaptive BoxWithConstraints)
        BoxWithConstraints(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .widthIn(max = 620.dp)
                .padding(vertical = 4.dp),
            contentAlignment = Alignment.Center
        ) {
            val sideRailWidth: Dp = if (maxWidth > 440.dp) 86.dp else 72.dp
            val maxBoardWidth = (maxWidth - sideRailWidth * 2 - 16.dp).coerceAtLeast(140.dp)
            val maxBoardHeight = maxHeight
            val boardHeightFromWidth = maxBoardWidth * 2f
            val finalBoardHeight = minOf(maxBoardHeight, boardHeightFromWidth)
            val finalBoardWidth = finalBoardHeight * 0.5f

            Row(
                modifier = Modifier.fillMaxSize(),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Left HUD Rail: HOLD + LEVEL + LINES + TIME
                Column(
                    modifier = Modifier
                        .width(sideRailWidth)
                        .fillMaxHeight(),
                    verticalArrangement = Arrangement.spacedBy(8.dp, Alignment.Top),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    HudPieceBox(
                        label = stringResource(R.string.hold_label),
                        piece = state.holdPiece,
                        dimmed = state.holdUsedThisTurn,
                        modifier = Modifier.fillMaxWidth()
                    )
                    HudStatCard(
                        label = stringResource(R.string.level_label),
                        value = state.level.toString(),
                        accent = ElectricCyan
                    )
                    HudStatCard(
                        label = if (state.mode == GameMode.SPRINT) "LEFT" else stringResource(R.string.lines_label),
                        value = if (state.mode == GameMode.SPRINT) {
                            (SPRINT_TARGET_LINES - state.lines).coerceAtLeast(0).toString()
                        } else {
                            state.lines.toString()
                        },
                        accent = EmeraldNeon
                    )
                    HudStatCard(
                        label = "TIME",
                        value = formatDuration(state.elapsedSeconds),
                        accent = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Spacer(modifier = Modifier.width(8.dp))

                // Center Playfield + Overlays
                Box(
                    modifier = Modifier
                        .width(finalBoardWidth)
                        .height(finalBoardHeight),
                    contentAlignment = Alignment.Center
                ) {
                    TetrisBoardCanvas(
                        state = state,
                        showGhost = ghostEnabled,
                        onTapRotate = {
                            triggerHaptic()
                            viewModel.rotateClockwise()
                        },
                        onMoveLeft = {
                            triggerHaptic()
                            viewModel.moveLeft()
                        },
                        onMoveRight = {
                            triggerHaptic()
                            viewModel.moveRight()
                        },
                        onSoftDrop = { viewModel.softDrop() },
                        onHardDrop = {
                            triggerHaptic(heavy = true)
                            viewModel.hardDrop()
                        },
                        modifier = Modifier.fillMaxSize()
                    )

                    // Floating Combo / Line Clear Banner
                    androidx.compose.animation.AnimatedVisibility(
                        visible = showBanner && state.lastBanner != null,
                        enter = fadeIn() + scaleIn(initialScale = 0.85f),
                        exit = fadeOut() + scaleOut(targetScale = 0.9f),
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .padding(top = 18.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = ObsidianElevated.copy(alpha = 0.92f),
                            border = BorderStroke(1.dp, ElectricCyan)
                        ) {
                            Text(
                                text = state.lastBanner.orEmpty(),
                                style = MonoMetricStyle.copy(fontSize = 12.sp),
                                color = ElectricCyan,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                            )
                        }
                    }

                    // Pause / Ready / Game Over Overlay
                    if (state.paused || state.isFinished) {
                        BoardOverlayCard(
                            state = state,
                            hasStarted = hasStarted,
                            isNewBest = isNewBest,
                            syncBadge = syncBadge,
                            onResume = { viewModel.resumeGame() },
                            onStartMode = { mode -> viewModel.startNewGame(mode) }
                        )
                    }
                }

                Spacer(modifier = Modifier.width(8.dp))

                // Right HUD Rail: NEXT 3 + SCORE + BEST
                Column(
                    modifier = Modifier
                        .width(sideRailWidth)
                        .fillMaxHeight(),
                    verticalArrangement = Arrangement.spacedBy(8.dp, Alignment.Top),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    HudNextQueueCard(
                        label = stringResource(R.string.next_label),
                        nextQueue = state.nextQueue.take(3),
                        modifier = Modifier.fillMaxWidth()
                    )
                    HudStatCard(
                        label = stringResource(R.string.score_label),
                        value = state.score.toString(),
                        accent = AmberGold
                    )
                    HudStatCard(
                        label = stringResource(R.string.best_label),
                        value = maxOf(bestScore, state.score).toString(),
                        accent = NeonMagenta
                    )
                }
            }
        }

        // Bottom Tactile Arcade Controls
        ArcadeControlsDeck(
            enabled = !state.paused && !state.isFinished,
            onLeft = {
                triggerHaptic()
                viewModel.moveLeft()
            },
            onRight = {
                triggerHaptic()
                viewModel.moveRight()
            },
            onSoftDrop = { viewModel.softDrop() },
            onHold = {
                triggerHaptic()
                viewModel.holdPiece()
            },
            onRotateCcw = {
                triggerHaptic()
                viewModel.rotateCounterClockwise()
            },
            onRotateCw = {
                triggerHaptic()
                viewModel.rotateClockwise()
            },
            onHardDrop = {
                triggerHaptic(heavy = true)
                viewModel.hardDrop()
            },
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 600.dp)
                .padding(top = 4.dp)
        )
    }
}

@Composable
private fun HudPieceBox(
    label: String,
    piece: com.example.game.TetrominoType?,
    dimmed: Boolean,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        color = ObsidianSurface,
        border = BorderStroke(1.dp, ObsidianBorder)
    ) {
        Column(
            modifier = Modifier.padding(vertical = 8.dp, horizontal = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(6.dp))
            MiniPiecePreview(
                type = piece,
                dimmed = dimmed,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(42.dp)
            )
        }
    }
}

@Composable
private fun HudNextQueueCard(
    label: String,
    nextQueue: List<com.example.game.TetrominoType>,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        color = ObsidianSurface,
        border = BorderStroke(1.dp, ObsidianBorder)
    ) {
        Column(
            modifier = Modifier.padding(vertical = 8.dp, horizontal = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            for (index in 0 until 3) {
                MiniPiecePreview(
                    type = nextQueue.getOrNull(index),
                    dimmed = index > 0,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(34.dp)
                )
            }
        }
    }
}

@Composable
private fun HudStatCard(
    label: String,
    value: String,
    accent: Color
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = ObsidianSurface,
        border = BorderStroke(1.dp, ObsidianBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(vertical = 7.dp, horizontal = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = value,
                style = MonoMetricStyle.copy(fontSize = 15.sp),
                color = accent,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun BoardOverlayCard(
    state: TetrisState,
    hasStarted: Boolean,
    isNewBest: Boolean,
    syncBadge: SyncBadgeState,
    onResume: () -> Unit,
    onStartMode: (GameMode) -> Unit
) {
    var selectedMode by remember(state.mode) { mutableStateOf(state.mode) }

    Surface(
        modifier = Modifier
            .fillMaxSize()
            .padding(8.dp),
        shape = RoundedCornerShape(16.dp),
        color = ObsidianNight.copy(alpha = 0.93f),
        border = BorderStroke(1.5.dp, if (state.victory) EmeraldNeon else ElectricCyan.copy(alpha = 0.65f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            if (state.isFinished) {
                Icon(
                    imageVector = Icons.Default.EmojiEvents,
                    contentDescription = null,
                    tint = if (state.victory) EmeraldNeon else AmberGold,
                    modifier = Modifier.size(34.dp)
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = if (state.victory) {
                        stringResource(R.string.sprint_complete_title)
                    } else {
                        stringResource(R.string.game_over_title)
                    },
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onBackground,
                    textAlign = TextAlign.Center
                )
                if (isNewBest) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "NEW PERSONAL BEST!",
                        style = MaterialTheme.typography.labelMedium,
                        color = AmberGold
                    )
                }
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = "${state.score} PTS",
                    style = MonoMetricStyle.copy(fontSize = 24.sp),
                    color = ElectricCyan
                )
                Text(
                    text = "${state.lines} Lines • Lv ${state.level} • ${formatDuration(state.elapsedSeconds)}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(10.dp))
                if (syncBadge != SyncBadgeState.Idle) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = if (syncBadge == SyncBadgeState.SyncedCloud) {
                                Icons.Default.CloudDone
                            } else {
                                Icons.Default.CloudQueue
                            },
                            contentDescription = null,
                            tint = if (syncBadge == SyncBadgeState.SyncedCloud) EmeraldNeon else AmberGold,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = if (syncBadge == SyncBadgeState.SyncedCloud) {
                                "Synced to Global Leaderboard"
                            } else {
                                "Saved locally • Queued for sync"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = if (syncBadge == SyncBadgeState.SyncedCloud) EmeraldNeon else AmberGold,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            } else {
                Text(
                    text = if (hasStarted) stringResource(R.string.pause_game) else stringResource(R.string.app_name),
                    style = MaterialTheme.typography.headlineSmall,
                    color = ElectricCyan
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = if (hasStarted) {
                        "Score ${state.score} • ${state.lines} lines"
                    } else {
                        "Select mode & stack blocks"
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Mode Chips
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                GameMode.entries.forEach { mode ->
                    FilterChip(
                        selected = selectedMode == mode,
                        onClick = { selectedMode = mode },
                        label = {
                            Text(
                                text = if (mode == GameMode.MARATHON) "Marathon" else "40L Sprint",
                                style = MaterialTheme.typography.labelSmall
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = ElectricCyan.copy(alpha = 0.22f),
                            selectedLabelColor = ElectricCyan
                        ),
                        modifier = Modifier.testTag("mode_chip_${mode.wireValue.lowercase()}")
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            if (!state.isFinished && hasStarted) {
                Button(
                    onClick = onResume,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("resume_game_button"),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = ElectricCyan,
                        contentColor = ObsidianNight
                    )
                ) {
                    Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(stringResource(R.string.resume_action), fontWeight = FontWeight.Bold)
                }
                Spacer(modifier = Modifier.height(8.dp))
            }

            val isPrimaryStart = state.isFinished || !hasStarted
            if (isPrimaryStart) {
                Button(
                    onClick = { onStartMode(selectedMode) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("start_game_button"),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = ElectricCyan,
                        contentColor = ObsidianNight
                    )
                ) {
                    Icon(
                        imageVector = if (state.isFinished) Icons.Default.Refresh else Icons.Default.PlayArrow,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (state.isFinished) stringResource(R.string.play_again) else stringResource(R.string.new_game),
                        fontWeight = FontWeight.Bold
                    )
                }
            } else {
                OutlinedButton(
                    onClick = { onStartMode(selectedMode) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("restart_game_button"),
                    border = BorderStroke(1.dp, ObsidianBorder)
                ) {
                    Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(stringResource(R.string.restart_action))
                }
            }
        }
    }
}

@Composable
private fun ArcadeControlsDeck(
    enabled: Boolean,
    onLeft: () -> Unit,
    onRight: () -> Unit,
    onSoftDrop: () -> Unit,
    onHold: () -> Unit,
    onRotateCcw: () -> Unit,
    onRotateCw: () -> Unit,
    onHardDrop: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Left D-Pad (Left, Soft Drop, Right with auto-repeat)
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            RepeatableArcadeButton(
                icon = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                contentDescription = "Move Left",
                enabled = enabled,
                onTrigger = onLeft,
                testTag = "control_left"
            )
            RepeatableArcadeButton(
                icon = Icons.Default.KeyboardArrowDown,
                contentDescription = "Soft Drop",
                enabled = enabled,
                repeatDelayMs = 65L,
                onTrigger = onSoftDrop,
                testTag = "control_soft_drop"
            )
            RepeatableArcadeButton(
                icon = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = "Move Right",
                enabled = enabled,
                onTrigger = onRight,
                testTag = "control_right"
            )
        }

        // Right Action Cluster (Hold, Rotate CCW, Rotate CW, Hard Drop)
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ArcadeActionButton(
                icon = Icons.Default.SwapHoriz,
                contentDescription = "Hold Piece",
                enabled = enabled,
                accent = NeonMagenta,
                onClick = onHold,
                testTag = "control_hold"
            )
            ArcadeActionButton(
                icon = Icons.AutoMirrored.Filled.RotateLeft,
                contentDescription = "Rotate Counter-Clockwise",
                enabled = enabled,
                accent = MaterialTheme.colorScheme.onSurface,
                onClick = onRotateCcw,
                testTag = "control_rotate_ccw"
            )
            ArcadeActionButton(
                icon = Icons.AutoMirrored.Filled.RotateRight,
                contentDescription = "Rotate Clockwise",
                enabled = enabled,
                accent = ElectricCyan,
                onClick = onRotateCw,
                testTag = "control_rotate_cw"
            )
            ArcadeActionButton(
                icon = Icons.Default.VerticalAlignBottom,
                contentDescription = "Hard Drop",
                enabled = enabled,
                accent = AmberGold,
                onClick = onHardDrop,
                testTag = "control_hard_drop"
            )
        }
    }
}

@Composable
private fun RepeatableArcadeButton(
    icon: ImageVector,
    contentDescription: String,
    enabled: Boolean,
    repeatDelayMs: Long = 85L,
    onTrigger: () -> Unit,
    testTag: String
) {
    val scope = rememberCoroutineScope()
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = ObsidianElevated,
        border = BorderStroke(1.dp, ObsidianBorder),
        modifier = Modifier
            .size(52.dp)
            .minimumInteractiveComponentSize()
            .testTag(testTag)
            .pointerInput(enabled) {
                if (!enabled) return@pointerInput
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    onTrigger()
                    val job = scope.launch {
                        delay(190L)
                        while (true) {
                            onTrigger()
                            delay(repeatDelayMs)
                        }
                    }
                    waitForUpOrCancellation()
                    job.cancel()
                }
            }
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = if (enabled) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.35f),
                modifier = Modifier.size(28.dp)
            )
        }
    }
}

@Composable
private fun ArcadeActionButton(
    icon: ImageVector,
    contentDescription: String,
    enabled: Boolean,
    accent: Color,
    onClick: () -> Unit,
    testTag: String
) {
    Button(
        onClick = onClick,
        enabled = enabled,
        contentPadding = PaddingValues(0.dp),
        shape = RoundedCornerShape(14.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = ObsidianElevated,
            contentColor = accent,
            disabledContainerColor = ObsidianSurface,
            disabledContentColor = accent.copy(alpha = 0.35f)
        ),
        border = BorderStroke(1.dp, accent.copy(alpha = if (enabled) 0.55f else 0.2f)),
        modifier = Modifier
            .size(52.dp)
            .minimumInteractiveComponentSize()
            .testTag(testTag)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            modifier = Modifier.size(24.dp)
        )
    }
}

fun formatDuration(totalSec: Int): String {
    val mins = totalSec / 60
    val secs = totalSec % 60
    return "%02d:%02d".format(mins, secs)
}
