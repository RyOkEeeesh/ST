package com.example.kadai8.ui.game

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import com.example.kadai8.R
import com.example.kadai8.domain.model.GameState
import com.example.kadai8.domain.model.GameStatus
import com.example.kadai8.ui.TestTags
import com.example.kadai8.ui.components.drawGameMark
import com.example.kadai8.ui.theme.LocalGameBoardColors
import kotlin.math.roundToInt

private val MAX_CELL_SIZE = 96.dp
private val MIN_RECOMMENDED_TAP_SIZE = 48.dp

@Composable
fun GameBoardSection(
    gameState: GameState,
    canTapBoard: Boolean,
    onCellTapped: (row: Int, col: Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val n = gameState.config.n
    val boardColors = LocalGameBoardColors.current
    val density = LocalDensity.current

    // 直前の1手に対する軽い描画アニメーション（DrawScope内のみで参照し再コンポーズを抑制）
    val lastMoveAnim = remember { Animatable(1f) }
    val historySize = gameState.history.size
    val lastMove = gameState.lastMove

    LaunchedEffect(historySize, lastMove) {
        if (lastMove != null && historySize > 0) {
            lastMoveAnim.snapTo(0f)
            lastMoveAnim.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 210, easing = FastOutSlowInEasing),
            )
        } else {
            lastMoveAnim.snapTo(1f)
        }
    }

    val winningCells: Set<Pair<Int, Int>> = remember(gameState.status) {
        (gameState.status as? GameStatus.Won)?.line?.toSet().orEmpty()
    }

    BoxWithConstraints(
        modifier = modifier,
        contentAlignment = Alignment.Center,
    ) {
        val controlsReserveHeight = if (maxWidth / n < MIN_RECOMMENDED_TAP_SIZE) 58.dp else 0.dp
        val availableHeight = (maxHeight - controlsReserveHeight).coerceAtLeast(160.dp)
        val maxBoardCap = MAX_CELL_SIZE * n
        val boardSizeDp = minOf(maxWidth, availableHeight, maxBoardCap)
        val boardSizePx = with(density) { boardSizeDp.toPx() }
        val baseCellSizeDp = boardSizeDp / n
        val needsZoomSupport = baseCellSizeDp < MIN_RECOMMENDED_TAP_SIZE || n >= 8
        val recommendedScale = if (baseCellSizeDp < MIN_RECOMMENDED_TAP_SIZE) {
            (MIN_RECOMMENDED_TAP_SIZE / baseCellSizeDp).coerceIn(1.5f, 3.8f)
        } else {
            2.0f
        }
        val maxScale = maxOf(3.2f, recommendedScale + 0.5f)

        var scale by remember(n) { mutableFloatStateOf(1f) }
        var offset by remember(n) { mutableStateOf(Offset.Zero) }

        fun clampOffset(candidate: Offset, targetScale: Float): Offset {
            if (targetScale <= 1.001f) return Offset.Zero
            val maxShift = (targetScale - 1f) * boardSizePx / 2f
            return Offset(
                x = candidate.x.coerceIn(-maxShift, maxShift),
                y = candidate.y.coerceIn(-maxShift, maxShift),
            )
        }

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Surface(
                modifier = Modifier
                    .size(boardSizeDp)
                    .testTag(TestTags.GAME_BOARD),
                shape = RoundedCornerShape(14.dp),
                color = boardColors.boardSurface,
                border = BorderStroke(2.dp, boardColors.boardBorder),
                shadowElevation = 3.dp,
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(RoundedCornerShape(14.dp))
                        .clipToBounds()
                        .then(
                            if (needsZoomSupport) {
                                Modifier.boardTransformGestures(
                                    boardSizePx = boardSizePx,
                                    maxScale = maxScale,
                                    getScale = { scale },
                                    getOffset = { offset },
                                    onTransform = { newScale, newOffset ->
                                        scale = newScale
                                        offset = clampOffset(newOffset, newScale)
                                    },
                                )
                            } else {
                                Modifier
                            },
                        ),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                scaleX = scale
                                scaleY = scale
                                translationX = offset.x
                                translationY = offset.y
                            },
                    ) {
                        // 1. 単一Canvasによる高速描画（60fps維持）
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val totalW = size.width
                            val cellPx = totalW / n

                            // 勝利ラインのセル背景ハイライト
                            for ((wr, wc) in winningCells) {
                                drawRect(
                                    color = boardColors.winningCellFill,
                                    topLeft = Offset(wc * cellPx, wr * cellPx),
                                    size = Size(cellPx, cellPx),
                                )
                            }

                            // 直前の手のハイライト（枠＋背景）
                            if (lastMove != null) {
                                val lr = lastMove.row
                                val lc = lastMove.col
                                drawRect(
                                    color = boardColors.lastMoveFill,
                                    topLeft = Offset(lc * cellPx, lr * cellPx),
                                    size = Size(cellPx, cellPx),
                                )
                                val inset = (cellPx * 0.05f).coerceAtLeast(1.5f)
                                drawRoundRect(
                                    color = boardColors.lastMoveBorder,
                                    topLeft = Offset(lc * cellPx + inset, lr * cellPx + inset),
                                    size = Size(cellPx - inset * 2f, cellPx - inset * 2f),
                                    cornerRadius = CornerRadius(inset * 1.5f, inset * 1.5f),
                                    style = Stroke(width = (cellPx * 0.055f).coerceIn(1.5f, 4f)),
                                )
                            }

                            // グリッド線
                            val gridStroke = if (n >= 12) 1.5f else 2.2f
                            for (i in 1 until n) {
                                val pos = i * cellPx
                                drawLine(
                                    color = boardColors.gridLine,
                                    start = Offset(pos, 0f),
                                    end = Offset(pos, totalW),
                                    strokeWidth = gridStroke,
                                )
                                drawLine(
                                    color = boardColors.gridLine,
                                    start = Offset(0f, pos),
                                    end = Offset(totalW, pos),
                                    strokeWidth = gridStroke,
                                )
                            }

                            // 15×15 盤面では視認性向上のため星（目印ドット）を描画
                            if (n == 15) {
                                val starIndices = intArrayOf(3, 7, 11)
                                val dotRadius = (cellPx * 0.08f).coerceAtLeast(2f)
                                for (sr in starIndices) {
                                    for (sc in starIndices) {
                                        drawCircle(
                                            color = boardColors.gridLine,
                                            radius = dotRadius,
                                            center = Offset(sc * cellPx, sr * cellPx),
                                        )
                                    }
                                }
                            }

                            // 各マスの記号（○ / ×）描画
                            val animProgress = lastMoveAnim.value
                            for (r in 0 until n) {
                                val rowCells = gameState.board[r]
                                for (c in 0 until n) {
                                    val mark = rowCells[c] ?: continue
                                    val isAnimatedLast =
                                        lastMove != null && lastMove.row == r && lastMove.col == c
                                    val progress = if (isAnimatedLast) animProgress else 1f
                                    drawGameMark(
                                        mark = mark,
                                        center = Offset((c + 0.5f) * cellPx, (r + 0.5f) * cellPx),
                                        cellSizePx = cellPx,
                                        colorO = boardColors.markO,
                                        colorX = boardColors.markX,
                                        progress = progress,
                                    )
                                }
                            }

                            // 勝利確定時の貫通ハイライトライン
                            val wonStatus = gameState.status as? GameStatus.Won
                            if (wonStatus != null && wonStatus.line.size >= 2) {
                                val first = wonStatus.line.first()
                                val last = wonStatus.line.last()
                                drawLine(
                                    color = boardColors.winningLine,
                                    start = Offset(
                                        x = (first.second + 0.5f) * cellPx,
                                        y = (first.first + 0.5f) * cellPx,
                                    ),
                                    end = Offset(
                                        x = (last.second + 0.5f) * cellPx,
                                        y = (last.first + 0.5f) * cellPx,
                                    ),
                                    strokeWidth = (cellPx * 0.10f).coerceIn(3f, 12f),
                                    cap = StrokeCap.Round,
                                )
                            }
                        }

                        // 2. TalkBack・UIテスト・セルタップ用の軽量グリッドオーバーレイ
                        BoardSemanticGridOverlay(
                            gameState = gameState,
                            winningCells = winningCells,
                            canTapBoard = canTapBoard,
                            onCellTapped = onCellTapped,
                        )
                    }
                }
            }

            if (needsZoomSupport) {
                Spacer(modifier = Modifier.height(6.dp))
                ZoomControlBar(
                    scale = scale,
                    recommendedScale = recommendedScale,
                    maxScale = maxScale,
                    onChangeScale = { target ->
                        val next = target.coerceIn(1f, maxScale)
                        val ratio = next / scale
                        scale = next
                        offset = clampOffset(offset * ratio, next)
                    },
                    onReset = {
                        scale = 1f
                        offset = Offset.Zero
                    },
                )
            }
        }
    }
}

@Composable
private fun BoardSemanticGridOverlay(
    gameState: GameState,
    winningCells: Set<Pair<Int, Int>>,
    canTapBoard: Boolean,
    onCellTapped: (row: Int, col: Int) -> Unit,
) {
    val n = gameState.config.n
    val lastMove = gameState.lastMove

    Layout(
        modifier = Modifier.fillMaxSize(),
        content = {
            for (r in 0 until n) {
                val rowList = gameState.board[r]
                for (c in 0 until n) {
                    val mark = rowList[c]
                    val cellDescription = if (mark == null) {
                        stringResource(R.string.cell_cd_empty, r + 1, c + 1)
                    } else {
                        stringResource(R.string.cell_cd_marked, r + 1, c + 1, mark.symbol)
                    }
                    val extraState = when {
                        (r to c) in winningCells -> "勝ちライン"
                        lastMove != null && lastMove.row == r && lastMove.col == c -> "直前の手"
                        else -> null
                    }
                    val interactionSource = remember { MutableInteractionSource() }
                    val clickableCell = canTapBoard && mark == null

                    Box(
                        modifier = Modifier
                            .testTag(TestTags.cell(r, c))
                            .semantics {
                                contentDescription = cellDescription
                                role = Role.Button
                                if (extraState != null) {
                                    stateDescription = extraState
                                }
                            }
                            .then(
                                if (clickableCell) {
                                    Modifier.clickable(
                                        interactionSource = interactionSource,
                                        indication = null,
                                        onClick = { onCellTapped(r, c) },
                                    )
                                } else {
                                    Modifier
                                },
                            ),
                    )
                }
            }
        },
    ) { measurables, constraints ->
        val width = constraints.maxWidth
        val height = constraints.maxHeight
        val placeables = measurables.mapIndexed { index, measurable ->
            val r = index / n
            val c = index % n
            val left = (c * width) / n
            val right = ((c + 1) * width) / n
            val top = (r * height) / n
            val bottom = ((r + 1) * height) / n
            val cellW = (right - left).coerceAtLeast(0)
            val cellH = (bottom - top).coerceAtLeast(0)
            Triple(
                left,
                top,
                measurable.measure(Constraints.fixed(cellW, cellH)),
            )
        }
        layout(width, height) {
            for ((left, top, placeable) in placeables) {
                placeable.place(left, top)
            }
        }
    }
}

@Composable
private fun ZoomControlBar(
    scale: Float,
    recommendedScale: Float,
    maxScale: Float,
    onChangeScale: (Float) -> Unit,
    onReset: () -> Unit,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        OutlinedButton(
            onClick = { onChangeScale((scale - 0.5f).coerceAtLeast(1f)) },
            enabled = scale > 1.02f,
            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
            modifier = Modifier.height(34.dp),
        ) {
            Text(
                text = "－ " + stringResource(R.string.game_zoom_out),
                style = MaterialTheme.typography.labelMedium,
            )
        }

        OutlinedButton(
            onClick = onReset,
            enabled = scale > 1.02f,
            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
            modifier = Modifier.height(34.dp),
        ) {
            Text(
                text = "${(scale * 100).roundToInt()}% (" + stringResource(R.string.game_zoom_reset) + ")",
                style = MaterialTheme.typography.labelMedium,
            )
        }

        OutlinedButton(
            onClick = {
                val target = if (scale < recommendedScale - 0.1f) {
                    recommendedScale
                } else {
                    (scale + 0.6f).coerceAtMost(maxScale)
                }
                onChangeScale(target)
            },
            enabled = scale < maxScale - 0.05f,
            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
            modifier = Modifier.height(34.dp),
        ) {
            Text(
                text = "＋ " + stringResource(R.string.game_zoom_in_48dp),
                style = MaterialTheme.typography.labelMedium,
            )
        }
    }
}

/**
 * 2本指ピンチズームおよび拡大時の1本指2軸パンを処理し、単純タップは子セルの clickable へ素通しするジェスチャー修飾子。
 */
private fun Modifier.boardTransformGestures(
    boardSizePx: Float,
    maxScale: Float,
    getScale: () -> Float,
    getOffset: () -> Offset,
    onTransform: (newScale: Float, newOffset: Offset) -> Unit,
): Modifier = pointerInput(boardSizePx, maxScale) {
    val touchSlop = viewConfiguration.touchSlop
    val center = Offset(boardSizePx / 2f, boardSizePx / 2f)

    awaitEachGesture {
        awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
        var isTransforming = false
        var accumulatedPan = Offset.Zero

        do {
            val event = awaitPointerEvent(pass = PointerEventPass.Initial)
            val pressedCount = event.changes.count { it.pressed }
            if (pressedCount == 0) break

            val zoomChange = event.calculateZoom()
            val panChange = event.calculatePan()
            val centroid = event.calculateCentroid(useCurrent = false)
            val currentScale = getScale()

            if (!isTransforming) {
                accumulatedPan += panChange
                val pinchStarted = pressedCount >= 2 && kotlin.math.abs(zoomChange - 1f) > 0.01f
                val twoFingerDrag = pressedCount >= 2 && accumulatedPan.getDistance() > touchSlop * 0.5f
                val zoomedPanStarted = currentScale > 1.01f && accumulatedPan.getDistance() > touchSlop

                if (pinchStarted || twoFingerDrag || zoomedPanStarted) {
                    isTransforming = true
                }
            }

            if (isTransforming) {
                val newScale = (currentScale * zoomChange).coerceIn(1f, maxScale)
                val effectiveZoom = newScale / currentScale
                val oldOffset = getOffset()
                val centroidFromCenter = if (centroid != Offset.Unspecified) {
                    centroid - center
                } else {
                    Offset.Zero
                }
                val newOffset = oldOffset * effectiveZoom +
                    centroidFromCenter * (1f - effectiveZoom) +
                    panChange

                onTransform(newScale, newOffset)
                event.changes.forEach { change ->
                    if (change.positionChanged()) {
                        change.consume()
                    }
                }
            }
        } while (event.changes.any { it.pressed })
    }
}
