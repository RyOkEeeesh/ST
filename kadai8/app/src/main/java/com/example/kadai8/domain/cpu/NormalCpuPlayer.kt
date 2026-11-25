package com.example.kadai8.domain.cpu

import com.example.kadai8.domain.model.GameState
import com.example.kadai8.domain.model.GameStatus
import com.example.kadai8.domain.model.Move
import kotlin.math.abs
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * ふつうAI（仕様 8.1）:
 * 1. 自分が即勝ちできる手があれば打つ
 * 2. 相手の即勝ちを防ぐ手があれば打つ
 * 3. 評価関数が最も高い手を打つ
 */
class NormalCpuPlayer : CpuPlayer {

    override suspend fun chooseMove(state: GameState): Move = withContext(Dispatchers.Default) {
        chooseMoveSync(state)
    }

    internal fun chooseMoveSync(state: GameState): Move {
        require(state.status == GameStatus.InProgress) { "Game is not in progress." }
        val n = state.config.n
        val m = state.config.m
        val exact = state.config.exactMatchOnly
        val cpuMark = state.currentMark

        if (state.history.isEmpty()) {
            val center = n / 2
            return Move(row = center, col = center, mark = cpuMark)
        }

        val cpuCode = BoardGrid.markToCode(cpuMark)
        val oppCode = BoardGrid.opponentCode(cpuCode)
        val grid = BoardGrid.fromGameState(state)
        val candidates = grid.getCandidateMoves(distance = 2)
        require(candidates.isNotEmpty()) { "Board has no empty cells." }

        // 1. 自分が即勝ちできる手があれば打つ
        if (state.history.size + 1 >= 2 * m - 1) {
            for (idx in candidates) {
                val r = idx / n
                val c = idx % n
                grid.set(r, c, cpuCode)
                val wins = grid.checkWinAt(r, c, cpuCode, m, exact)
                grid.set(r, c, BoardGrid.EMPTY)
                if (wins) {
                    return Move(row = r, col = c, mark = cpuMark)
                }
            }
        }

        // 2. 相手の即勝ちを防ぐ手があれば打つ（複数ある場合は評価値が最も高い手）
        val blockingCells = buildList {
            for (idx in candidates) {
                val r = idx / n
                val c = idx % n
                grid.set(r, c, oppCode)
                val opponentWouldWin = grid.checkWinAt(r, c, oppCode, m, exact)
                grid.set(r, c, BoardGrid.EMPTY)
                if (opponentWouldWin) {
                    add(idx)
                }
            }
        }

        val searchPool = if (blockingCells.isNotEmpty()) {
            blockingCells.toIntArray()
        } else {
            candidates
        }

        // 3. 評価関数が最も高い手を打つ
        var bestIdx = searchPool[0]
        var bestScore = Long.MIN_VALUE
        var bestCenterPenalty = Int.MAX_VALUE

        for (idx in searchPool) {
            val r = idx / n
            val c = idx % n
            grid.set(r, c, cpuCode)
            val evalScore = BoardEvaluator.evaluate(
                grid = grid,
                m = m,
                exactMatchOnly = exact,
                perspectiveCode = cpuCode,
                nextToMoveCode = oppCode,
            )
            grid.set(r, c, BoardGrid.EMPTY)

            val centerPenalty = abs(2 * r - (n - 1)) + abs(2 * c - (n - 1))
            if (evalScore > bestScore || (evalScore == bestScore && centerPenalty < bestCenterPenalty)) {
                bestScore = evalScore
                bestCenterPenalty = centerPenalty
                bestIdx = idx
            }
        }

        return Move(row = bestIdx / n, col = bestIdx % n, mark = cpuMark)
    }
}
