package com.example.kadai8.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.kadai8.domain.model.Mark
import com.example.kadai8.ui.theme.LocalGameBoardColors

/**
 * 仕様 5.5: 記号は Canvas で描画する（○ は円、× は2本の線）。
 * [progress] (0f..1f) により描画時のストロークアニメーションを表現する。
 */
fun DrawScope.drawGameMark(
    mark: Mark,
    center: Offset,
    cellSizePx: Float,
    colorO: Color,
    colorX: Color,
    progress: Float = 1f,
) {
    val clampedProgress = progress.coerceIn(0f, 1f)
    if (clampedProgress <= 0f) return

    val strokeWidth = (cellSizePx * 0.115f).coerceIn(2.2f, 16f)
    val radius = (cellSizePx * 0.30f).coerceAtLeast(3f)

    when (mark) {
        Mark.O -> {
            drawArc(
                color = colorO,
                startAngle = -90f,
                sweepAngle = 360f * clampedProgress,
                useCenter = false,
                topLeft = Offset(center.x - radius, center.y - radius),
                size = Size(radius * 2f, radius * 2f),
                style = Stroke(width = strokeWidth, cap = StrokeCap.Round),
            )
        }
        Mark.X -> {
            val firstStroke = (clampedProgress * 2f).coerceIn(0f, 1f)
            val secondStroke = ((clampedProgress - 0.5f) * 2f).coerceIn(0f, 1f)
            val start1 = Offset(center.x - radius, center.y - radius)
            val end1 = Offset(
                x = start1.x + (radius * 2f) * firstStroke,
                y = start1.y + (radius * 2f) * firstStroke,
            )
            drawLine(
                color = colorX,
                start = start1,
                end = end1,
                strokeWidth = strokeWidth,
                cap = StrokeCap.Round,
            )

            if (secondStroke > 0f) {
                val start2 = Offset(center.x + radius, center.y - radius)
                val end2 = Offset(
                    x = start2.x - (radius * 2f) * secondStroke,
                    y = start2.y + (radius * 2f) * secondStroke,
                )
                drawLine(
                    color = colorX,
                    start = start2,
                    end = end2,
                    strokeWidth = strokeWidth,
                    cap = StrokeCap.Round,
                )
            }
        }
    }
}

@Composable
fun MarkCanvasIcon(
    mark: Mark,
    modifier: Modifier = Modifier,
    size: Dp = 24.dp,
) {
    val boardColors = LocalGameBoardColors.current
    Canvas(modifier = modifier.size(size)) {
        val side = this.size.minDimension
        drawGameMark(
            mark = mark,
            center = Offset(this.size.width / 2f, this.size.height / 2f),
            cellSizePx = side * 1.25f,
            colorO = boardColors.markO,
            colorX = boardColors.markX,
            progress = 1f,
        )
    }
}
