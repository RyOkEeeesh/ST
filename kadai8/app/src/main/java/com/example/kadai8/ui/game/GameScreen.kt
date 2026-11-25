package com.example.kadai8.ui.game

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.kadai8.R
import com.example.kadai8.domain.model.CpuDifficulty
import com.example.kadai8.domain.model.GameMode
import com.example.kadai8.domain.model.GameStatus
import com.example.kadai8.domain.model.Mark
import com.example.kadai8.ui.TestTags
import com.example.kadai8.ui.components.MarkCanvasIcon
import com.example.kadai8.ui.feedback.rememberGameFeedbackController

@Composable
fun GameRoute(
    viewModel: GameViewModel,
    onNavigateToSettings: () -> Unit,
    onNavigateToHome: () -> Unit,
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val feedbackController = rememberGameFeedbackController()

    LaunchedEffect(viewModel, feedbackController) {
        viewModel.sideEffects.collect { sideEffect ->
            when (sideEffect) {
                is GameSideEffect.Feedback -> {
                    val latest = viewModel.uiState.value
                    feedbackController.trigger(
                        event = sideEffect.event,
                        soundEnabled = latest.soundEnabled,
                        hapticsEnabled = latest.hapticsEnabled,
                    )
                }
                is GameSideEffect.NavigateOut -> {
                    when (sideEffect.destination) {
                        LeaveDestination.SETTINGS -> onNavigateToSettings()
                        LeaveDestination.HOME -> onNavigateToHome()
                    }
                }
            }
        }
    }

    // 端末の戻るボタン: ゲーム中は確認ダイアログを表示（仕様 6）
    BackHandler(enabled = uiState.gameState.status == GameStatus.InProgress) {
        viewModel.onEvent(GameUiEvent.RequestLeave(LeaveDestination.SETTINGS))
    }

    GameScreen(
        uiState = uiState,
        onEvent = viewModel::onEvent,
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun GameScreen(
    uiState: GameUiState,
    onEvent: (GameUiEvent) -> Unit,
) {
    val gameState = uiState.gameState
    val config = gameState.config

    Scaffold(
        topBar = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                // 設定サマリ行（仕様 5.4: 例 15×15 / 5目）
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier.weight(1f),
                    ) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.secondaryContainer,
                        ) {
                            Text(
                                text = stringResource(
                                    R.string.game_summary_format,
                                    config.n,
                                    config.m,
                                ),
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier
                                    .padding(horizontal = 10.dp, vertical = 5.dp)
                                    .testTag(TestTags.GAME_SUMMARY_TEXT),
                            )
                        }

                        if (config.exactMatchOnly) {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = MaterialTheme.colorScheme.tertiaryContainer,
                            ) {
                                Text(
                                    text = stringResource(
                                        R.string.game_summary_exact_badge,
                                        config.m,
                                    ),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onTertiaryContainer,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                                )
                            }
                        }

                        if (uiState.gameMode == GameMode.CPU) {
                            val diffLabel = when (uiState.cpuDifficulty) {
                                CpuDifficulty.EASY -> stringResource(R.string.difficulty_easy)
                                CpuDifficulty.NORMAL -> stringResource(R.string.difficulty_normal)
                                CpuDifficulty.HARD -> stringResource(R.string.difficulty_hard)
                            }
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant,
                            ) {
                                Text(
                                    text = stringResource(R.string.game_summary_cpu_badge, diffLabel),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                                )
                            }
                        }
                    }

                    val soundCd = stringResource(R.string.game_toggle_sound_cd)
                    TextButton(
                        onClick = { onEvent(GameUiEvent.ToggleSound) },
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                        modifier = Modifier.semantics { contentDescription = soundCd },
                    ) {
                        Text(
                            text = if (uiState.soundEnabled) "♪ ON" else "♪ OFF",
                            style = MaterialTheme.typography.labelMedium,
                        )
                    }
                }

                // 現在の手番・状態バー（仕様 4.1 / 4.2 / 5.4）
                TurnStatusBanner(
                    uiState = uiState,
                    onShowResultDialog = { onEvent(GameUiEvent.ShowResultDialog) },
                )
            }
        },
        bottomBar = {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                FilledTonalButton(
                    onClick = { onEvent(GameUiEvent.UndoClicked) },
                    enabled = uiState.canUndo,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag(TestTags.GAME_UNDO_BUTTON),
                    contentPadding = PaddingValues(horizontal = 8.dp),
                ) {
                    Text(
                        text = stringResource(R.string.game_undo),
                        style = MaterialTheme.typography.labelLarge,
                    )
                }

                OutlinedButton(
                    onClick = { onEvent(GameUiEvent.RestartClicked) },
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag(TestTags.GAME_RESTART_BUTTON),
                    contentPadding = PaddingValues(horizontal = 8.dp),
                ) {
                    Text(
                        text = stringResource(R.string.game_restart),
                        style = MaterialTheme.typography.labelLarge,
                    )
                }

                OutlinedButton(
                    onClick = { onEvent(GameUiEvent.RequestLeave(LeaveDestination.HOME)) },
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag(TestTags.GAME_MENU_BUTTON),
                    contentPadding = PaddingValues(horizontal = 8.dp),
                ) {
                    Text(
                        text = stringResource(R.string.game_to_menu),
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
            }
        },
    ) { innerPadding ->
        GameBoardSection(
            gameState = gameState,
            canTapBoard = uiState.canTapBoard,
            onCellTapped = { row, col ->
                onEvent(GameUiEvent.CellTapped(row, col))
            },
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 16.dp, vertical = 6.dp),
        )
    }

    // 結果ダイアログ（仕様 5.6）
    if (uiState.showResultDialog && gameState.status != GameStatus.InProgress) {
        GameResultDialog(
            uiState = uiState,
            onPlayAgain = { onEvent(GameUiEvent.PlayAgainFromResult) },
            onChangeSettings = { onEvent(GameUiEvent.RequestLeave(LeaveDestination.SETTINGS)) },
            onBackToMenu = { onEvent(GameUiEvent.RequestLeave(LeaveDestination.HOME)) },
            onInspectBoard = { onEvent(GameUiEvent.DismissResultDialog) },
        )
    }

    // 「最初から」確認ダイアログ（仕様 6）
    if (uiState.showRestartConfirmDialog) {
        AlertDialog(
            onDismissRequest = { onEvent(GameUiEvent.CancelRestart) },
            title = { Text(stringResource(R.string.confirm_restart_title)) },
            text = { Text(stringResource(R.string.confirm_restart_message)) },
            confirmButton = {
                Button(onClick = { onEvent(GameUiEvent.ConfirmRestart) }) {
                    Text(stringResource(R.string.confirm_restart_ok))
                }
            },
            dismissButton = {
                TextButton(onClick = { onEvent(GameUiEvent.CancelRestart) }) {
                    Text(stringResource(R.string.common_cancel))
                }
            },
        )
    }

    // ゲーム中断確認ダイアログ（仕様 6）
    if (uiState.pendingLeaveDestination != null) {
        AlertDialog(
            onDismissRequest = { onEvent(GameUiEvent.CancelLeave) },
            title = { Text(stringResource(R.string.confirm_leave_title)) },
            text = { Text(stringResource(R.string.confirm_leave_message)) },
            confirmButton = {
                Button(onClick = { onEvent(GameUiEvent.ConfirmLeave) }) {
                    Text(stringResource(R.string.confirm_leave_ok))
                }
            },
            dismissButton = {
                TextButton(onClick = { onEvent(GameUiEvent.CancelLeave) }) {
                    Text(stringResource(R.string.common_cancel))
                }
            },
        )
    }
}

@Composable
private fun TurnStatusBanner(
    uiState: GameUiState,
    onShowResultDialog: () -> Unit,
) {
    val gameState = uiState.gameState
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        ),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f),
            ) {
                when (val status = gameState.status) {
                    GameStatus.InProgress -> {
                        MarkCanvasIcon(mark = gameState.currentMark, size = 28.dp)
                        Spacer(modifier = Modifier.width(12.dp))
                        if (uiState.isCpuThinking) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.2.dp,
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = stringResource(R.string.game_turn_cpu_thinking),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.testTag(TestTags.GAME_STATUS_TEXT),
                            )
                        } else {
                            val label = if (uiState.gameMode == GameMode.CPU &&
                                gameState.currentMark == uiState.playerMark
                            ) {
                                stringResource(
                                    R.string.game_turn_player,
                                    gameState.currentMark.symbol,
                                )
                            } else {
                                stringResource(
                                    R.string.game_turn_local,
                                    gameState.currentMark.symbol,
                                )
                            }
                            Text(
                                text = label,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.testTag(TestTags.GAME_STATUS_TEXT),
                            )
                        }
                    }

                    is GameStatus.Won -> {
                        MarkCanvasIcon(mark = status.winner, size = 28.dp)
                        Spacer(modifier = Modifier.width(12.dp))
                        val winText = if (status.winner == Mark.O) {
                            stringResource(R.string.result_o_wins)
                        } else {
                            stringResource(R.string.result_x_wins)
                        }
                        Text(
                            text = winText,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.testTag(TestTags.GAME_STATUS_TEXT),
                        )
                    }

                    GameStatus.Draw -> {
                        Text(
                            text = stringResource(R.string.result_draw),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.testTag(TestTags.GAME_STATUS_TEXT),
                        )
                    }
                }
            }

            if (gameState.status == GameStatus.InProgress) {
                Text(
                    text = stringResource(R.string.game_move_counter, gameState.history.size + 1),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else if (!uiState.showResultDialog) {
                AssistChip(
                    onClick = onShowResultDialog,
                    label = { Text(stringResource(R.string.game_show_result_dialog)) },
                )
            }
        }
    }
}

@Composable
private fun GameResultDialog(
    uiState: GameUiState,
    onPlayAgain: () -> Unit,
    onChangeSettings: () -> Unit,
    onBackToMenu: () -> Unit,
    onInspectBoard: () -> Unit,
) {
    val status = uiState.gameState.status
    val titleText = when (status) {
        is GameStatus.Won -> if (status.winner == Mark.O) {
            stringResource(R.string.result_o_wins)
        } else {
            stringResource(R.string.result_x_wins)
        }
        GameStatus.Draw -> stringResource(R.string.result_draw)
        GameStatus.InProgress -> ""
    }

    val subtitleText = if (uiState.gameMode == GameMode.CPU) {
        when (status) {
            is GameStatus.Won -> if (status.winner == uiState.playerMark) {
                stringResource(R.string.result_cpu_you_won)
            } else {
                stringResource(R.string.result_cpu_you_lost)
            }
            GameStatus.Draw -> stringResource(R.string.result_cpu_draw)
            GameStatus.InProgress -> ""
        }
    } else {
        stringResource(R.string.result_local_subtitle, uiState.gameState.history.size)
    }

    Dialog(onDismissRequest = onInspectBoard) {
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .testTag(TestTags.RESULT_DIALOG),
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surface,
            ),
            elevation = CardDefaults.cardElevation(defaultElevation = 8.dp),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (status is GameStatus.Won) {
                    MarkCanvasIcon(mark = status.winner, size = 48.dp)
                }

                Text(
                    text = titleText,
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.testTag(TestTags.RESULT_TITLE_TEXT),
                )

                Text(
                    text = subtitleText,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )

                Spacer(modifier = Modifier.height(6.dp))

                Button(
                    onClick = onPlayAgain,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp),
                    shape = RoundedCornerShape(12.dp),
                ) {
                    Text(stringResource(R.string.result_play_again))
                }

                FilledTonalButton(
                    onClick = onChangeSettings,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(46.dp),
                    shape = RoundedCornerShape(12.dp),
                ) {
                    Text(stringResource(R.string.result_change_settings))
                }

                OutlinedButton(
                    onClick = onBackToMenu,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(46.dp),
                    shape = RoundedCornerShape(12.dp),
                ) {
                    Text(stringResource(R.string.result_back_to_menu))
                }

                TextButton(onClick = onInspectBoard) {
                    Text(stringResource(R.string.result_inspect_board))
                }
            }
        }
    }
}
