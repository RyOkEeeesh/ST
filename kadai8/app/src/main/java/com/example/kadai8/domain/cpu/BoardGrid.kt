package com.example.kadai8.domain.cpu

import com.example.kadai8.domain.model.GameState
import com.example.kadai8.domain.model.Mark

/**
 * 探索の高速化・GC負荷削減のためのフラット配列盤面表現（domain内部用）。
 */
internal class BoardGrid private constructor(
    val n: Int,
    val cells: IntArray,
    var stoneCount: Int,
) {
    fun get(row: Int, col: Int): Int = cells[row * n + col]

    fun set(row: Int, col: Int, code: Int) {
        val idx = row * n + col
        val prev = cells[idx]
        if (prev == EMPTY && code != EMPTY) {
            stoneCount++
        } else if (prev != EMPTY && code == EMPTY) {
            stoneCount--
        }
        cells[idx] = code
    }

    fun getAllEmptyCells(): IntArray {
        val emptyCount = n * n - stoneCount
        val result = IntArray(emptyCount)
        var pos = 0
        for (i in cells.indices) {
            if (cells[i] == EMPTY) {
                result[pos++] = i
            }
        }
        return result
    }

    /**
     * 既存の石からチェビシェフ距離 [distance] マス以内の空きマス一覧を返す。
     * 盤面が空のときは中央の1マスのみを返す。
     */
    fun getCandidateMoves(distance: Int = 2): IntArray {
        if (stoneCount == 0) {
            val center = n / 2
            return intArrayOf(center * n + center)
        }
        // n <= 3 のとき距離2以内は盤面全域と一致する
        if (n <= 1 + distance) {
            return getAllEmptyCells()
        }

        val candidates = IntArray(n * n - stoneCount)
        var count = 0
        for (r in 0 until n) {
            val rowOffset = r * n
            val minNr = maxOf(0, r - distance)
            val maxNr = minOf(n - 1, r + distance)
            for (c in 0 until n) {
                val idx = rowOffset + c
                if (cells[idx] != EMPTY) continue

                val minNc = maxOf(0, c - distance)
                val maxNc = minOf(n - 1, c + distance)
                var hasNeighbor = false
                outer@ for (nr in minNr..maxNr) {
                    val nrOffset = nr * n
                    for (nc in minNc..maxNc) {
                        if (cells[nrOffset + nc] != EMPTY) {
                            hasNeighbor = true
                            break@outer
                        }
                    }
                }
                if (hasNeighbor) {
                    candidates[count++] = idx
                }
            }
        }

        return if (count > 0) {
            candidates.copyOf(count)
        } else {
            getAllEmptyCells()
        }
    }

    /**
     * (row, col) に [markCode] が置かれている前提で、そのマスを含む勝利ラインが成立しているか O(m) で判定する。
     */
    fun checkWinAt(
        row: Int,
        col: Int,
        markCode: Int,
        m: Int,
        exactMatchOnly: Boolean,
    ): Boolean {
        for (dirIdx in 0 until 4) {
            val dr = DR[dirIdx]
            val dc = DC[dirIdx]
            var count = 1

            var r = row - dr
            var c = col - dc
            while (r in 0 until n && c in 0 until n && cells[r * n + c] == markCode) {
                count++
                if (!exactMatchOnly && count >= m) return true
                r -= dr
                c -= dc
            }

            r = row + dr
            c = col + dc
            while (r in 0 until n && c in 0 until n && cells[r * n + c] == markCode) {
                count++
                if (!exactMatchOnly && count >= m) return true
                r += dr
                c += dc
            }

            if (exactMatchOnly) {
                if (count == m) return true
            } else {
                if (count >= m) return true
            }
        }
        return false
    }

    companion object {
        const val EMPTY = 0
        const val CODE_O = 1
        const val CODE_X = 2

        private val DR = intArrayOf(0, 1, 1, 1)
        private val DC = intArrayOf(1, 0, 1, -1)

        fun markToCode(mark: Mark): Int = if (mark == Mark.O) CODE_O else CODE_X

        fun opponentCode(code: Int): Int = 3 - code

        fun fromGameState(state: GameState): BoardGrid {
            val n = state.config.n
            val cells = IntArray(n * n)
            var stones = 0
            for (r in 0 until n) {
                val rowList = state.board[r]
                val offset = r * n
                for (c in 0 until n) {
                    val mark = rowList[c]
                    if (mark != null) {
                        cells[offset + c] = markToCode(mark)
                        stones++
                    }
                }
            }
            return BoardGrid(n = n, cells = cells, stoneCount = stones)
        }
    }
}
