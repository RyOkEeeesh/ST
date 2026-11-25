package com.example.kadai8.domain.cpu

import com.example.kadai8.domain.engine.GameRules
import com.example.kadai8.domain.model.GameConfig
import com.example.kadai8.domain.model.GameState
import com.example.kadai8.domain.model.GameStatus
import com.example.kadai8.domain.model.Mark
import kotlin.random.Random
import kotlin.system.measureTimeMillis
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CpuPlayerTest {

    private fun buildState(
        config: GameConfig,
        moves: List<Pair<Int, Int>>,
    ): GameState {
        var state = GameRules.createInitialState(config)
        for ((r, c) in moves) {
            state = GameRules.makeMove(state, r, c)
        }
        return state
    }

    @Test
    fun normalCpu_alwaysPicksImmediateWinningMove() = runBlocking {
        val config = GameConfig(n = 5, m = 4, firstMark = Mark.O)
        // O: (1,1),(1,2),(1,3) -> 次に O の番で (1,0) または (1,4) で即勝ち
        val state = buildState(
            config = config,
            moves = listOf(
                1 to 1, // O
                3 to 0, // X
                1 to 2, // O
                3 to 1, // X
                1 to 3, // O
                4 to 4, // X
            ),
        )
        val cpu = NormalCpuPlayer()
        val chosen = cpu.chooseMove(state)
        val after = GameRules.makeMove(state, chosen.row, chosen.col)
        assertTrue("Normal CPU must win immediately", after.status is GameStatus.Won)
        assertEquals(Mark.O, (after.status as GameStatus.Won).winner)
    }

    @Test
    fun normalCpu_alwaysBlocksOpponentImmediateWinningMove() = runBlocking {
        val config = GameConfig(n = 5, m = 4, firstMark = Mark.O)
        // O が (0,0),(1,1),(2,2) と並べており、(3,3) を止めないと次の O の手で斜め4連即負け
        val state = buildState(
            config = config,
            moves = listOf(
                0 to 0, // O
                0 to 4, // X
                1 to 1, // O
                1 to 4, // X
                2 to 2, // O -> 次は X(CPU) の手番
            ),
        )
        val cpu = NormalCpuPlayer()
        val chosen = cpu.chooseMove(state)
        assertEquals(3 to 3, chosen.row to chosen.col)
    }

    @Test
    fun hardCpu_picksCenterOnEmptyBoard_andRespondsWithinTwoSecondsOn15x15() = runBlocking {
        val config = GameConfig(n = 15, m = 5, firstMark = Mark.O)
        val hardCpu = HardCpuPlayer()

        // 空盤面では中央 (7, 7) を選ぶ
        val emptyState = GameRules.createInitialState(config)
        val openingMove = hardCpu.chooseMove(emptyState)
        assertEquals(7 to 7, openingMove.row to openingMove.col)

        // 中盤盤面での思考時間テスト（最大2秒以内、かつ相手の4連リーチを確実に防ぐ）
        val midGameState = buildState(
            config = config,
            moves = listOf(
                7 to 7, // O
                7 to 8, // X
                8 to 7, // O
                6 to 8, // X
                9 to 7, // O
                8 to 6, // X
                10 to 7, // O -> O が縦4連 (7,7)..(10,7)！ (6,7) と (11,7) が空いている状況を作る前に片側が塞がれた4連も検証
            ),
        )
        var chosenMove: Pair<Int, Int>? = null
        val elapsed = measureTimeMillis {
            val m = hardCpu.chooseMove(midGameState)
            chosenMove = m.row to m.col
        }
        assertTrue("Hard CPU on 15x15 took ${elapsed}ms (> 2000ms)", elapsed < 2_000L)
        assertTrue(
            "Hard CPU must block open-ended 4 at (6,7) or (11,7), got $chosenMove",
            chosenMove == (6 to 7) || chosenMove == (11 to 7),
        )
    }

    @Test
    fun hardCpu_neverLosesOn3x3_asFirstPlayerAndSecondPlayer() = runBlocking {
        val hardCpu = HardCpuPlayer()
        val config = GameConfig(n = 3, m = 3, firstMark = Mark.O)

        // CPU が先手(O)のとき、後手(X)の全ての合法応手に対して一度も負けないことを完全検証
        assertCpuNeverLosesAllBranches(
            state = GameRules.createInitialState(config),
            cpuMark = Mark.O,
            cpu = hardCpu,
        )

        // CPU が後手(X)のとき、先手(O)の全ての初手・応手に対して一度も負けないことを完全検証
        assertCpuNeverLosesAllBranches(
            state = GameRules.createInitialState(config),
            cpuMark = Mark.X,
            cpu = hardCpu,
        )
    }

    private suspend fun assertCpuNeverLosesAllBranches(
        state: GameState,
        cpuMark: Mark,
        cpu: CpuPlayer,
    ) {
        when (val status = state.status) {
            is GameStatus.Won -> {
                assertNotEquals(
                    "Hard CPU ($cpuMark) lost with move history: ${state.history}",
                    cpuMark.opponent,
                    status.winner,
                )
                return
            }
            GameStatus.Draw -> return
            GameStatus.InProgress -> Unit
        }

        if (state.currentMark == cpuMark) {
            val cpuMove = cpu.chooseMove(state)
            val next = GameRules.makeMove(state, cpuMove.row, cpuMove.col)
            assertCpuNeverLosesAllBranches(next, cpuMark, cpu)
        } else {
            val n = state.config.n
            for (r in 0 until n) {
                for (c in 0 until n) {
                    if (state.board[r][c] == null) {
                        val next = GameRules.makeMove(state, r, c)
                        assertCpuNeverLosesAllBranches(next, cpuMark, cpu)
                    }
                }
            }
        }
    }

    @Test
    fun easyCpu_picksWinningMoveRoughly30PercentWhenAvailable() = runBlocking {
        val config = GameConfig(n = 4, m = 3, firstMark = Mark.O)
        // 空きマスが多数ある中で (0,2) のみが O の即勝ち手
        val state = buildState(
            config = config,
            moves = listOf(
                0 to 0, // O
                3 to 0, // X
                0 to 1, // O
                3 to 1, // X
            ),
        )
        val easyCpu = EasyCpuPlayer(random = Random(42))
        var winMovePicked = 0
        val trials = 400
        repeat(trials) {
            val move = easyCpu.chooseMove(state)
            if (move.row == 0 && move.col == 2) {
                winMovePicked++
            }
        }
        // 確率 0.30 + 残り 0.70 * (1/12) ≈ 0.358 なので 20%〜52% の範囲に十分収まる
        val ratio = winMovePicked.toDouble() / trials
        assertTrue("Expected ~0.36 win pick rate, but got $ratio", ratio in 0.22..0.50)
    }
}
