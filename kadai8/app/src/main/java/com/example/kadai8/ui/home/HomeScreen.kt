package com.example.kadai8.ui.home

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.kadai8.R
import com.example.kadai8.domain.model.GameMode
import com.example.kadai8.domain.model.Mark
import com.example.kadai8.domain.model.MatchStats
import com.example.kadai8.ui.TestTags
import com.example.kadai8.ui.components.drawGameMark
import com.example.kadai8.ui.theme.LocalGameBoardColors

@Composable
fun HomeRoute(
    viewModel: HomeViewModel,
    onNavigateToSettings: (GameMode) -> Unit,
    onNavigateToRules: () -> Unit,
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    HomeScreen(
        uiState = uiState,
        onEvent = viewModel::onEvent,
        onSelectMode = onNavigateToSettings,
        onOpenRules = onNavigateToRules,
    )
}

@Composable
fun HomeScreen(
    uiState: HomeUiState,
    onEvent: (HomeUiEvent) -> Unit,
    onSelectMode: (GameMode) -> Unit,
    onOpenRules: () -> Unit,
) {
    Scaffold { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Spacer(modifier = Modifier.height(8.dp))

            // タイトル＆ロゴセクション
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                HeroBoardEmblem(modifier = Modifier.size(116.dp))
                Spacer(modifier = Modifier.height(16.dp))
                Text(
                    text = stringResource(R.string.app_name),
                    style = MaterialTheme.typography.displaySmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = stringResource(R.string.app_subtitle),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = stringResource(R.string.app_description),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
            }

            Spacer(modifier = Modifier.height(24.dp))

            // メインメニューボタン群（仕様 5.2）
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Button(
                    onClick = { onSelectMode(GameMode.LOCAL) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(64.dp)
                        .testTag(TestTags.HOME_LOCAL_BUTTON),
                    shape = RoundedCornerShape(16.dp),
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = stringResource(R.string.home_local_match),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = stringResource(R.string.home_local_match_desc),
                            style = MaterialTheme.typography.labelSmall,
                        )
                    }
                }

                FilledTonalButton(
                    onClick = { onSelectMode(GameMode.CPU) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(64.dp)
                        .testTag(TestTags.HOME_CPU_BUTTON),
                    shape = RoundedCornerShape(16.dp),
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = stringResource(R.string.home_cpu_match),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = stringResource(R.string.home_cpu_match_desc),
                            style = MaterialTheme.typography.labelSmall,
                        )
                    }
                }

                OutlinedButton(
                    onClick = onOpenRules,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag(TestTags.HOME_RULES_BUTTON),
                    shape = RoundedCornerShape(16.dp),
                ) {
                    Text(
                        text = stringResource(R.string.home_rules),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            // 対戦成績サマリカード
            StatsSummaryCard(
                stats = uiState.stats,
                onOpenDetails = { onEvent(HomeUiEvent.OpenStatsDialog) },
            )
        }
    }

    if (uiState.showStatsDialog) {
        StatsDetailDialog(
            stats = uiState.stats,
            onDismiss = { onEvent(HomeUiEvent.DismissStatsDialog) },
            onRequestReset = { onEvent(HomeUiEvent.RequestResetStats) },
        )
    }

    if (uiState.showResetConfirmDialog) {
        AlertDialog(
            onDismissRequest = { onEvent(HomeUiEvent.CancelResetStats) },
            title = { Text(stringResource(R.string.stats_reset_confirm_title)) },
            text = { Text(stringResource(R.string.stats_reset_confirm_message)) },
            confirmButton = {
                Button(onClick = { onEvent(HomeUiEvent.ConfirmResetStats) }) {
                    Text(stringResource(R.string.common_confirm_ok))
                }
            },
            dismissButton = {
                TextButton(onClick = { onEvent(HomeUiEvent.CancelResetStats) }) {
                    Text(stringResource(R.string.common_cancel))
                }
            },
        )
    }
}

@Composable
private fun HeroBoardEmblem(modifier: Modifier = Modifier) {
    val boardColors = LocalGameBoardColors.current
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = boardColors.boardSurface),
        elevation = CardDefaults.cardElevation(defaultElevation = 4.dp),
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .padding(14.dp),
        ) {
            val w = size.width
            val cell = w / 3f
            for (i in 1..2) {
                val p = cell * i
                drawLine(
                    color = boardColors.gridLine,
                    start = Offset(p, 0f),
                    end = Offset(p, w),
                    strokeWidth = 3f,
                    cap = StrokeCap.Round,
                )
                drawLine(
                    color = boardColors.gridLine,
                    start = Offset(0f, p),
                    end = Offset(w, p),
                    strokeWidth = 3f,
                    cap = StrokeCap.Round,
                )
            }

            val sampleMarks = listOf(
                Triple(0, 0, Mark.O),
                Triple(0, 2, Mark.X),
                Triple(1, 1, Mark.O),
                Triple(2, 0, Mark.X),
                Triple(2, 2, Mark.O),
            )
            for ((r, c, mark) in sampleMarks) {
                drawGameMark(
                    mark = mark,
                    center = Offset((c + 0.5f) * cell, (r + 0.5f) * cell),
                    cellSizePx = cell,
                    colorO = boardColors.markO,
                    colorX = boardColors.markX,
                    progress = 1f,
                )
            }

            drawLine(
                color = boardColors.winningLine,
                start = Offset(0.35f * cell, 0.35f * cell),
                end = Offset(2.65f * cell, 2.65f * cell),
                strokeWidth = 4.5f,
                cap = StrokeCap.Round,
            )
        }
    }
}

@Composable
private fun StatsSummaryCard(
    stats: MatchStats,
    onOpenDetails: () -> Unit,
) {
    val totalCpuWins = stats.cpuEasy.wins + stats.cpuNormal.wins + stats.cpuHard.wins
    val totalCpuLosses = stats.cpuEasy.losses + stats.cpuNormal.losses + stats.cpuHard.losses
    val totalCpuDraws = stats.cpuEasy.draws + stats.cpuNormal.draws + stats.cpuHard.draws

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag(TestTags.HOME_STATS_CARD),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        ),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.home_stats_title),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                )
                TextButton(onClick = onOpenDetails) {
                    Text(stringResource(R.string.home_stats_detail_button))
                }
            }
            Text(
                text = stringResource(
                    R.string.home_stats_cpu_summary,
                    totalCpuWins,
                    totalCpuLosses,
                    totalCpuDraws,
                ),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = stringResource(
                    R.string.home_stats_local_summary,
                    stats.local.oWins,
                    stats.local.xWins,
                    stats.local.draws,
                ),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun StatsDetailDialog(
    stats: MatchStats,
    onDismiss: () -> Unit,
    onRequestReset: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.stats_dialog_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = stringResource(R.string.home_cpu_match),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                )
                Text(
                    text = stringResource(
                        R.string.stats_cpu_row,
                        stringResource(R.string.difficulty_easy),
                        stats.cpuEasy.wins,
                        stats.cpuEasy.losses,
                        stats.cpuEasy.draws,
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                )
                Text(
                    text = stringResource(
                        R.string.stats_cpu_row,
                        stringResource(R.string.difficulty_normal),
                        stats.cpuNormal.wins,
                        stats.cpuNormal.losses,
                        stats.cpuNormal.draws,
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                )
                Text(
                    text = stringResource(
                        R.string.stats_cpu_row,
                        stringResource(R.string.difficulty_hard),
                        stats.cpuHard.wins,
                        stats.cpuHard.losses,
                        stats.cpuHard.draws,
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                )

                HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))

                Text(
                    text = stringResource(R.string.home_local_match),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                )
                Text(
                    text = stringResource(
                        R.string.stats_local_row,
                        stats.local.oWins,
                        stats.local.xWins,
                        stats.local.draws,
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.common_close))
            }
        },
        dismissButton = {
            TextButton(onClick = onRequestReset) {
                Text(
                    text = stringResource(R.string.stats_reset_button),
                    color = MaterialTheme.colorScheme.error,
                )
            }
        },
    )
}
