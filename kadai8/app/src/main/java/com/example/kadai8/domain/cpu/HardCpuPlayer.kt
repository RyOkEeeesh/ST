package com.example.kadai8.domain.cpu

import com.example.kadai8.domain.model.GameState
import com.example.kadai8.domain.model.GameStatus
import com.example.kadai8.domain.model.Move
import kotlin.coroutines.coroutineContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext

/**
 * つよいAI（仕様 8.1 / 8.3 / 8.4）:
 * - 評価関数 + 深さ制限つき Minimax（αβ枝刈り + 反復深化）
 * - 候補手絞り込み（距離2マス以内、空盤面は中央）
 * - 評価値順の手の並べ替えによる αβ枝刈り効率化
 * - 3×3 は全探索で必敗しない強さ、15×15 は深さ2〜3目安
 * - 1手あたり最大2秒以内の時間制限（時間切れ時は完了済み深さの最善手を採用）
 */
class HardCpuPlayer(
    private val timeLimitMs: Long = DEFAULT_TIME_LIMIT_MS,
) : CpuPlayer {

    private class SearchTimeoutException : Exception(null, null, false, false)

    override suspend fun chooseMove(state: GameState): Move = withContext(Dispatchers.Default) {
        require(state.status == GameStatus.InProgress) { "Game is not in progress." }
        val n = state.config.n
        val m = state.config.m
        val exact = state.config.exactMatchOnly
        val cpuMark = state.currentMark

        // 盤面が空のときは中央に打つ
        if (state.history.isEmpty()) {
            val center = n / 2
            return@withContext Move(row = center, col = center, mark = cpuMark)
        }

        val cpuCode = BoardGrid.markToCode(cpuMark)
        val oppCode = BoardGrid.opponentCode(cpuCode)
        val grid = BoardGrid.fromGameState(state)
        val candidates = grid.getCandidateMoves(distance = 2)
        require(candidates.isNotEmpty()) { "Board has no empty cells." }

        if (candidates.size == 1) {
            val only = candidates[0]
            return@withContext Move(row = only / n, col = only % n, mark = cpuMark)
        }

        // 1手で勝てる手があれば即座に選択
        if (state.history.size + 1 >= 2 * m - 1) {
            for (idx in candidates) {
                val r = idx / n
                val c = idx % n
                grid.set(r, c, cpuCode)
                val wins = grid.checkWinAt(r, c, cpuCode, m, exact)
                grid.set(r, c, BoardGrid.EMPTY)
                if (wins) {
                    return@withContext Move(row = r, col = c, mark = cpuMark)
                }
            }
        }

        val orderedRootMoves = orderMoves(
            grid = grid,
            candidates = candidates,
            moverCode = cpuCode,
            m = m,
            exactMatchOnly = exact,
            preferredFirst = -1,
        )

        var bestMoveIdx = orderedRootMoves[0]
        val emptyCount = n * n - state.history.size
        val maxDepth = computeMaxDepth(n = n, emptyCount = emptyCount)

        // n <= 3 は全探索しても数ミリ秒なので時間切れ打ち切りを行わず完全読み切る
        val enforceDeadline = n > 3
        val deadlineNanos = System.nanoTime() + timeLimitMs * 1_000_000L
        var visitedNodes = 0

        suspend fun checkAbortAndDeadline() {
            visitedNodes++
            if ((visitedNodes and 63) == 0) {
                coroutineContext.ensureActive()
                if (enforceDeadline && System.nanoTime() >= deadlineNanos) {
                    throw SearchTimeoutException()
                }
            }
        }

        suspend fun minimax(
            lastRow: Int,
            lastCol: Int,
            lastCode: Int,
            remainingDepth: Int,
            ply: Int,
            alphaInit: Long,
            betaInit: Long,
            maximizing: Boolean,
        ): Long {
            checkAbortAndDeadline()

            if (grid.stoneCount >= 2 * m - 1 && grid.checkWinAt(lastRow, lastCol, lastCode, m, exact)) {
                return if (lastCode == cpuCode) {
                    BoardEvaluator.WIN_SCORE - ply
                } else {
                    -BoardEvaluator.WIN_SCORE + ply
                }
            }

            if (grid.stoneCount >= n * n) {
                return 0L
            }

            val nextCode = if (maximizing) cpuCode else oppCode
            if (remainingDepth <= 0) {
                return BoardEvaluator.evaluate(
                    grid = grid,
                    m = m,
                    exactMatchOnly = exact,
                    perspectiveCode = cpuCode,
                    nextToMoveCode = nextCode,
                )
            }

            val rawMoves = grid.getCandidateMoves(distance = 2)
            val moves = if (remainingDepth >= 2 || rawMoves.size > 6) {
                orderMoves(
                    grid = grid,
                    candidates = rawMoves,
                    moverCode = nextCode,
                    m = m,
                    exactMatchOnly = exact,
                    preferredFirst = -1,
                )
            } else {
                rawMoves
            }

            var alpha = alphaInit
            var beta = betaInit

            if (maximizing) {
                var maxEval = Long.MIN_VALUE / 2
                for (idx in moves) {
                    val r = idx / n
                    val c = idx % n
                    grid.set(r, c, cpuCode)
                    val eval = try {
                        minimax(
                            lastRow = r,
                            lastCol = c,
                            lastCode = cpuCode,
                            remainingDepth = remainingDepth - 1,
                            ply = ply + 1,
                            alphaInit = alpha,
                            betaInit = beta,
                            maximizing = false,
                        )
                    } finally {
                        grid.set(r, c, BoardGrid.EMPTY)
                    }
                    if (eval > maxEval) maxEval = eval
                    if (eval > alpha) alpha = eval
                    if (beta <= alpha) break
                }
                return maxEval
            } else {
                var minEval = Long.MAX_VALUE / 2
                for (idx in moves) {
                    val r = idx / n
                    val c = idx % n
                    grid.set(r, c, oppCode)
                    val eval = try {
                        minimax(
                            lastRow = r,
                            lastCol = c,
                            lastCode = oppCode,
                            remainingDepth = remainingDepth - 1,
                            ply = ply + 1,
                            alphaInit = alpha,
                            betaInit = beta,
                            maximizing = true,
                        )
                    } finally {
                        grid.set(r, c, BoardGrid.EMPTY)
                    }
                    if (eval < minEval) minEval = eval
                    if (eval < beta) beta = eval
                    if (beta <= alpha) break
                }
                return minEval
            }
        }

        try {
            var currentRootOrder = orderedRootMoves
            for (depth in 1..maxDepth) {
                coroutineContext.ensureActive()
                if (enforceDeadline && System.nanoTime() >= deadlineNanos) break

                currentRootOrder = orderMoves(
                    grid = grid,
                    candidates = currentRootOrder,
                    moverCode = cpuCode,
                    m = m,
                    exactMatchOnly = exact,
                    preferredFirst = bestMoveIdx,
                )

                var depthBestMove = currentRootOrder[0]
                var depthBestScore = Long.MIN_VALUE / 2
                var alpha = Long.MIN_VALUE / 2
                val beta = Long.MAX_VALUE / 2

                for (idx in currentRootOrder) {
                    val r = idx / n
                    val c = idx % n
                    grid.set(r, c, cpuCode)
                    val score = try {
                        minimax(
                            lastRow = r,
                            lastCol = c,
                            lastCode = cpuCode,
                            remainingDepth = depth - 1,
                            ply = 1,
                            alphaInit = alpha,
                            betaInit = beta,
                            maximizing = false,
                        )
                    } finally {
                        grid.set(r, c, BoardGrid.EMPTY)
                    }

                    if (score > depthBestScore) {
                        depthBestScore = score
                        depthBestMove = idx
                    }
                    if (score > alpha) {
                        alpha = score
                    }
                }

                bestMoveIdx = depthBestMove
                // 必勝手順が見つかった場合はそれ以上深く読む必要はない
                if (depthBestScore >= BoardEvaluator.WIN_SCORE - 100) {
                    break
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: SearchTimeoutException) {
            // 時間切れ時は直前の完了済み深さでの bestMoveIdx をそのまま採用する
        }

        Move(row = bestMoveIdx / n, col = bestMoveIdx % n, mark = cpuMark)
    }

    private fun computeMaxDepth(n: Int, emptyCount: Int): Int {
        val targetDepth = when {
            n <= 3 -> emptyCount // 3×3 は終局まで全探索
            n == 4 -> 7
            n <= 6 -> 5
            n <= 10 -> 4
            else -> 3 // 11×11〜15×15 は深さ3を目安
        }
        return minOf(emptyCount, targetDepth)
    }

    private fun orderMoves(
        grid: BoardGrid,
        candidates: IntArray,
        moverCode: Int,
        m: Int,
        exactMatchOnly: Boolean,
        preferredFirst: Int,
    ): IntArray {
        val size = candidates.size
        if (size <= 1) return candidates.copyOf()

        val n = grid.n
        val result = candidates.copyOf()
        val scores = LongArray(size)
        for (i in 0 until size) {
            val idx = result[i]
            scores[i] = if (idx == preferredFirst) {
                Long.MAX_VALUE
            } else {
                BoardEvaluator.scoreMoveForOrdering(
                    grid = grid,
                    row = idx / n,
                    col = idx % n,
                    moverCode = moverCode,
                    m = m,
                    exactMatchOnly = exactMatchOnly,
                )
            }
        }

        // 要素数は最大225個なのでアロケーションなしの挿入ソート（降順）が非常に高速
        for (i in 1 until size) {
            val keyIdx = result[i]
            val keyScore = scores[i]
            var j = i - 1
            while (j >= 0 && scores[j] < keyScore) {
                result[j + 1] = result[j]
                scores[j + 1] = scores[j]
                j--
            }
            result[j + 1] = keyIdx
            scores[j + 1] = keyScore
        }
        return result
    }

    companion object {
        const val DEFAULT_TIME_LIMIT_MS = 1_800L
    }
}
