package com.example.kadai8.ui.rules

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.kadai8.R
import com.example.kadai8.domain.model.Mark
import com.example.kadai8.ui.components.drawGameMark
import com.example.kadai8.ui.theme.LocalGameBoardColors

/**
 * 仕様 5.7: ルール説明画面（基本ルールと、n・m の意味を図つきで説明する）。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RulesScreen(
    onBack: () -> Unit,
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.rules_title)) },
                navigationIcon = {
                    TextButton(onClick = onBack) {
                        Text("← " + stringResource(R.string.common_back))
                    }
                },
            )
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            // 1. 基本ルール + 図解
            RuleSectionCard(
                title = stringResource(R.string.rules_basic_title),
                body = stringResource(R.string.rules_basic_body),
            ) {
                BasicThreeInARowDiagram()
            }

            // 2. n と m の意味 + 5×5・4目並べ図解
            RuleSectionCard(
                title = stringResource(R.string.rules_nm_title),
                body = stringResource(R.string.rules_nm_body),
            ) {
                BoardSizeAndWinLengthDiagram()
            }

            // 3. 長連ルール + 図解
            RuleSectionCard(
                title = stringResource(R.string.rules_overline_title),
                body = stringResource(R.string.rules_overline_body),
            ) {
                OverlineComparisonDiagram()
            }

            // 4. 操作方法・CPU説明
            RuleSectionCard(
                title = stringResource(R.string.rules_controls_title),
                body = stringResource(R.string.rules_controls_body),
            )

            Spacer(modifier = Modifier.height(12.dp))
        }
    }
}

@Composable
private fun RuleSectionCard(
    title: String,
    body: String,
    diagram: (@Composable () -> Unit)? = null,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        ),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary,
            )
            Text(
                text = body,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            if (diagram != null) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    diagram()
                }
            }
        }
    }
}

@Composable
private fun BasicThreeInARowDiagram() {
    val boardColors = LocalGameBoardColors.current
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = boardColors.boardSurface,
            border = BorderStroke(1.5.dp, boardColors.boardBorder),
            modifier = Modifier.size(114.dp),
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val n = 3
                val cell = size.width / n
                for (i in 0 until n) {
                    drawRect(
                        color = boardColors.winningCellFill,
                        topLeft = Offset(i * cell, i * cell),
                        size = Size(cell, cell),
                    )
                }
                for (i in 1 until n) {
                    val p = i * cell
                    drawLine(boardColors.gridLine, Offset(p, 0f), Offset(p, size.width), 2f)
                    drawLine(boardColors.gridLine, Offset(0f, p), Offset(size.width, p), 2f)
                }
                val marks = listOf(
                    Triple(0, 0, Mark.O),
                    Triple(0, 1, Mark.X),
                    Triple(1, 1, Mark.O),
                    Triple(2, 0, Mark.X),
                    Triple(2, 2, Mark.O),
                )
                for ((r, c, m) in marks) {
                    drawGameMark(
                        mark = m,
                        center = Offset((c + 0.5f) * cell, (r + 0.5f) * cell),
                        cellSizePx = cell,
                        colorO = boardColors.markO,
                        colorX = boardColors.markX,
                    )
                }
                drawLine(
                    color = boardColors.winningLine,
                    start = Offset(0.5f * cell, 0.5f * cell),
                    end = Offset(2.5f * cell, 2.5f * cell),
                    strokeWidth = 4f,
                    cap = StrokeCap.Round,
                )
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                text = "例: n=3, m=3",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
            )
            Text(
                text = "縦・横・斜めのいずれかに\n3個連続で並んだら勝ち！",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun BoardSizeAndWinLengthDiagram() {
    val boardColors = LocalGameBoardColors.current
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = boardColors.boardSurface,
            border = BorderStroke(1.5.dp, boardColors.boardBorder),
            modifier = Modifier.size(135.dp),
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val n = 5
                val cell = size.width / n
                // 2行目(r=2)の c=1..4 に4個並びハイライト
                for (c in 1..4) {
                    drawRect(
                        color = boardColors.winningCellFill,
                        topLeft = Offset(c * cell, 2 * cell),
                        size = Size(cell, cell),
                    )
                }
                for (i in 1 until n) {
                    val p = i * cell
                    drawLine(boardColors.gridLine, Offset(p, 0f), Offset(p, size.width), 1.8f)
                    drawLine(boardColors.gridLine, Offset(0f, p), Offset(size.width, p), 1.8f)
                }
                val marks = listOf(
                    Triple(2, 1, Mark.X),
                    Triple(2, 2, Mark.X),
                    Triple(2, 3, Mark.X),
                    Triple(2, 4, Mark.X),
                    Triple(1, 1, Mark.O),
                    Triple(1, 2, Mark.O),
                    Triple(3, 2, Mark.O),
                )
                for ((r, c, m) in marks) {
                    drawGameMark(
                        mark = m,
                        center = Offset((c + 0.5f) * cell, (r + 0.5f) * cell),
                        cellSizePx = cell,
                        colorO = boardColors.markO,
                        colorX = boardColors.markX,
                    )
                }
                drawLine(
                    color = boardColors.winningLine,
                    start = Offset(1.5f * cell, 2.5f * cell),
                    end = Offset(4.5f * cell, 2.5f * cell),
                    strokeWidth = 3.5f,
                    cap = StrokeCap.Round,
                )
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                text = "例: n=5 (5×5盤面)\nm=4 (4個並びで勝利)",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
            )
            Text(
                text = "盤面の端から端まで埋めなくても、\n連続 m 個（ここでは4個）が\n揃った時点で決着します。",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun OverlineComparisonDiagram() {
    val boardColors = LocalGameBoardColors.current
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Surface(
            shape = RoundedCornerShape(10.dp),
            color = boardColors.boardSurface,
            border = BorderStroke(1.5.dp, boardColors.boardBorder),
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp),
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val cols = 6
                val cellW = size.width / cols
                val cellH = size.height
                val minSide = minOf(cellW, cellH)
                for (i in 1 until cols) {
                    drawLine(boardColors.gridLine, Offset(i * cellW, 0f), Offset(i * cellW, cellH), 1.8f)
                }
                // c = 0..4 に ○ を5個連続描画（m=4 に対して5個並びの長連例）
                for (c in 0..4) {
                    drawGameMark(
                        mark = Mark.O,
                        center = Offset((c + 0.5f) * cellW, cellH / 2f),
                        cellSizePx = minSide,
                        colorO = boardColors.markO,
                        colorX = boardColors.markX,
                    )
                }
            }
        }
        Text(
            text = "例: m=4 設定で ○ が 5個連続 になった場合\n・通常（m個以上）：○の勝ち　／　・ちょうどm個のみ：まだ勝敗つかず続行",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
