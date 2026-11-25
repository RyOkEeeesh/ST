package com.example.kadai8.domain.cpu

import com.example.kadai8.domain.model.GameState
import com.example.kadai8.domain.model.GameStatus
import com.example.kadai8.domain.model.Move
import kotlin.random.Random
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * かんたんAI:
 * 空きマスからランダムに選ぶ。ただし自分が即勝ちできる手があれば確率30%で打つ（仕様 8.1）。
 */
class EasyCpuPlayer(
    private val random: Random = Random.Default,
    private val winMoveProbability: Double = 0.30,
) : CpuPlayer {

    override suspend fun chooseMove(state: GameState): Move = withContext(Dispatchers.Default) {
        require(state.status == GameStatus.InProgress) { "Game is not in progress." }
        val n = state.config.n
        val m = state.config.m
        val exact = state.config.exactMatchOnly
        val cpuMark = state.currentMark
        val cpuCode = BoardGrid.markToCode(cpuMark)
        val grid = BoardGrid.fromGameState(state)
        val emptyCells = grid.getAllEmptyCells()
        require(emptyCells.isNotEmpty()) { "Board has no empty cells." }

        if (state.history.size + 1 >= 2 * m - 1) {
            val winningCells = buildList {
                for (idx in emptyCells) {
                    val r = idx / n
                    val c = idx % n
                    grid.set(r, c, cpuCode)
                    val wins = grid.checkWinAt(r, c, cpuCode, m, exact)
                    grid.set(r, c, BoardGrid.EMPTY)
                    if (wins) add(idx)
                }
            }
            if (winningCells.isNotEmpty() && random.nextDouble() < winMoveProbability) {
                val chosen = winningCells[random.nextInt(winningCells.size)]
                return@withContext Move(row = chosen / n, col = chosen % n, mark = cpuMark)
            }
        }

        val chosen = emptyCells[random.nextInt(emptyCells.size)]
        Move(row = chosen / n, col = chosen % n, mark = cpuMark)
    }
}
