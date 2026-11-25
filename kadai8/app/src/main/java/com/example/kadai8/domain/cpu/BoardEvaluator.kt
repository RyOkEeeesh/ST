package com.example.kadai8.domain.cpu

import kotlin.math.abs

/**
 * 盤面上の長さ m の全ウィンドウを走査する評価関数（仕様 8.2）。
 *
 * - 相手の石がなく自分の石が k 個あるウィンドウ → +10^k
 * - 自分の石がなく相手の石が k 個あるウィンドウ → -10^k
 * - 両者の石が混在するウィンドウ → 0
 * - 評価値 = 自分のスコア − 相手のスコア
 */
internal object BoardEvaluator {

    const val WIN_SCORE: Long = 1_000_000_000_000_000_000L // 10^18

    private val POW10: LongArray = LongArray(16).apply {
        this[0] = 0L
        var value = 10L
        for (i in 1..15) {
            this[i] = value
            value *= 10L
        }
    }

    private val DR = intArrayOf(0, 1, 1, 1)
    private val DC = intArrayOf(1, 0, 1, -1)

    fun evaluate(
        grid: BoardGrid,
        m: Int,
        exactMatchOnly: Boolean,
        perspectiveCode: Int,
        nextToMoveCode: Int = 0,
    ): Long {
        val n = grid.n
        val oppCode = BoardGrid.opponentCode(perspectiveCode)
        var myScore = 0L
        var oppScore = 0L

        // 1. 横方向 (dr = 0, dc = 1)
        for (r in 0 until n) {
            for (c in 0..(n - m)) {
                val delta = evaluateWindow(
                    grid = grid,
                    sr = r,
                    sc = c,
                    dr = 0,
                    dc = 1,
                    m = m,
                    exactMatchOnly = exactMatchOnly,
                    perspectiveCode = perspectiveCode,
                    oppCode = oppCode,
                    nextToMoveCode = nextToMoveCode,
                )
                if (delta > 0) myScore += delta else if (delta < 0) oppScore -= delta
            }
        }

        // 2. 縦方向 (dr = 1, dc = 0)
        for (r in 0..(n - m)) {
            for (c in 0 until n) {
                val delta = evaluateWindow(
                    grid = grid,
                    sr = r,
                    sc = c,
                    dr = 1,
                    dc = 0,
                    m = m,
                    exactMatchOnly = exactMatchOnly,
                    perspectiveCode = perspectiveCode,
                    oppCode = oppCode,
                    nextToMoveCode = nextToMoveCode,
                )
                if (delta > 0) myScore += delta else if (delta < 0) oppScore -= delta
            }
        }

        // 3. 右下斜め (dr = 1, dc = 1)
        for (r in 0..(n - m)) {
            for (c in 0..(n - m)) {
                val delta = evaluateWindow(
                    grid = grid,
                    sr = r,
                    sc = c,
                    dr = 1,
                    dc = 1,
                    m = m,
                    exactMatchOnly = exactMatchOnly,
                    perspectiveCode = perspectiveCode,
                    oppCode = oppCode,
                    nextToMoveCode = nextToMoveCode,
                )
                if (delta > 0) myScore += delta else if (delta < 0) oppScore -= delta
            }
        }

        // 4. 左下斜め (dr = 1, dc = -1)
        for (r in 0..(n - m)) {
            for (c in (m - 1) until n) {
                val delta = evaluateWindow(
                    grid = grid,
                    sr = r,
                    sc = c,
                    dr = 1,
                    dc = -1,
                    m = m,
                    exactMatchOnly = exactMatchOnly,
                    perspectiveCode = perspectiveCode,
                    oppCode = oppCode,
                    nextToMoveCode = nextToMoveCode,
                )
                if (delta > 0) myScore += delta else if (delta < 0) oppScore -= delta
            }
        }

        return myScore - oppScore
    }

    private fun evaluateWindow(
        grid: BoardGrid,
        sr: Int,
        sc: Int,
        dr: Int,
        dc: Int,
        m: Int,
        exactMatchOnly: Boolean,
        perspectiveCode: Int,
        oppCode: Int,
        nextToMoveCode: Int,
    ): Long {
        val n = grid.n
        val cells = grid.cells
        var myCount = 0
        var oppCount = 0
        var r = sr
        var c = sc
        for (i in 0 until m) {
            val code = cells[r * n + c]
            if (code == perspectiveCode) {
                myCount++
                if (oppCount > 0) return 0L
            } else if (code == oppCode) {
                oppCount++
                if (myCount > 0) return 0L
            }
            r += dr
            c += dc
        }

        if (myCount > 0) {
            if (exactMatchOnly && isOverlineBlocked(cells, n, sr, sc, dr, dc, m, perspectiveCode)) {
                return 0L
            }
            val base = POW10[myCount]
            return if (nextToMoveCode == perspectiveCode && myCount == m - 1) base * 5L else base
        }

        if (oppCount > 0) {
            if (exactMatchOnly && isOverlineBlocked(cells, n, sr, sc, dr, dc, m, oppCode)) {
                return 0L
            }
            val base = POW10[oppCount]
            val penalty = if (nextToMoveCode == oppCode && oppCount == m - 1) base * 5L else base
            return -penalty
        }

        return 0L
    }

    private fun isOverlineBlocked(
        cells: IntArray,
        n: Int,
        sr: Int,
        sc: Int,
        dr: Int,
        dc: Int,
        m: Int,
        targetCode: Int,
    ): Boolean {
        val prevR = sr - dr
        val prevC = sc - dc
        if (prevR in 0 until n && prevC in 0 until n && cells[prevR * n + prevC] == targetCode) {
            return true
        }
        val nextR = sr + m * dr
        val nextC = sc + m * dc
        if (nextR in 0 until n && nextC in 0 until n && cells[nextR * n + nextC] == targetCode) {
            return true
        }
        return false
    }

    /**
     * αβ枝刈りのための高速な手の並べ替え用スコア（対象マスを通る長さ m のウィンドウのみを O(m) で評価）。
     */
    fun scoreMoveForOrdering(
        grid: BoardGrid,
        row: Int,
        col: Int,
        moverCode: Int,
        m: Int,
        exactMatchOnly: Boolean,
    ): Long {
        val n = grid.n
        val oppCode = BoardGrid.opponentCode(moverCode)

        grid.set(row, col, moverCode)
        val winsImmediately = grid.checkWinAt(row, col, moverCode, m, exactMatchOnly)
        grid.set(row, col, BoardGrid.EMPTY)
        if (winsImmediately) return WIN_SCORE / 2

        grid.set(row, col, oppCode)
        val blocksImmediateLoss = grid.checkWinAt(row, col, oppCode, m, exactMatchOnly)
        grid.set(row, col, BoardGrid.EMPTY)
        if (blocksImmediateLoss) return WIN_SCORE / 4

        val cells = grid.cells
        var score = 0L
        for (dirIdx in 0 until 4) {
            val dr = DR[dirIdx]
            val dc = DC[dirIdx]
            for (offset in 0 until m) {
                val sr = row - offset * dr
                val sc = col - offset * dc
                val er = sr + (m - 1) * dr
                val ec = sc + (m - 1) * dc
                if (sr !in 0 until n || sc !in 0 until n || er !in 0 until n || ec !in 0 until n) {
                    continue
                }
                var myCount = 0
                var oppCount = 0
                var r = sr
                var c = sc
                var mixed = false
                for (step in 0 until m) {
                    if (r != row || c != col) {
                        val code = cells[r * n + c]
                        if (code == moverCode) {
                            myCount++
                            if (oppCount > 0) {
                                mixed = true
                                break
                            }
                        } else if (code == oppCode) {
                            oppCount++
                            if (myCount > 0) {
                                mixed = true
                                break
                            }
                        }
                    }
                    r += dr
                    c += dc
                }
                if (mixed) continue
                if (oppCount == 0) {
                    if (!exactMatchOnly || !isOverlineBlocked(cells, n, sr, sc, dr, dc, m, moverCode)) {
                        score += POW10[myCount + 1] - POW10[myCount]
                    }
                } else if (myCount == 0) {
                    if (!exactMatchOnly || !isOverlineBlocked(cells, n, sr, sc, dr, dc, m, oppCode)) {
                        score += POW10[oppCount]
                    }
                }
            }
        }

        val centerDist = abs(2 * row - (n - 1)) + abs(2 * col - (n - 1))
        val centerBonus = (2 * n - centerDist).coerceAtLeast(0).toLong()
        return score * 32L + centerBonus
    }
}
