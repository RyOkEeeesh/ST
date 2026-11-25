package com.example.kadai8.domain.engine

import com.example.kadai8.domain.model.GameConfig
import com.example.kadai8.domain.model.GameMode
import com.example.kadai8.domain.model.GameSettings
import com.example.kadai8.domain.model.GameState
import com.example.kadai8.domain.model.GameStatus
import com.example.kadai8.domain.model.Mark
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class GameRulesTest {

    private fun playSequence(
        config: GameConfig,
        coords: List<Pair<Int, Int>>,
        onWinCheck: (() -> Unit)? = null,
    ): GameState {
        var state = GameRules.createInitialState(config)
        for ((r, c) in coords) {
            state = GameRules.makeMove(state, r, c, onWinCheckInvoked = onWinCheck)
        }
        return state
    }

    @Test
    fun winDetection_horizontal_atBottomEdge() {
        val config = GameConfig(n = 4, m = 3, firstMark = Mark.O)
        // O: (3,1), (3,2), (3,3) 下端・右角を含む横3連
        val state = playSequence(
            config = config,
            coords = listOf(
                3 to 1, // O
                0 to 0, // X
                3 to 2, // O
                0 to 1, // X
                3 to 3, // O wins
            ),
        )
        val won = state.status as GameStatus.Won
        assertEquals(Mark.O, won.winner)
        assertEquals(listOf(3 to 1, 3 to 2, 3 to 3), won.line)
    }

    @Test
    fun winDetection_vertical_atRightEdge() {
        val config = GameConfig(n = 5, m = 4, firstMark = Mark.X)
        // X: (0,4), (1,4), (2,4), (3,4) 右端の縦4連
        val state = playSequence(
            config = config,
            coords = listOf(
                0 to 4, // X
                0 to 0, // O
                1 to 4, // X
                1 to 0, // O
                2 to 4, // X
                2 to 0, // O
                3 to 4, // X wins
            ),
        )
        val won = state.status as GameStatus.Won
        assertEquals(Mark.X, won.winner)
        assertEquals(listOf(0 to 4, 1 to 4, 2 to 4, 3 to 4), won.line)
    }

    @Test
    fun winDetection_diagonalDownRight_mEqualsN() {
        val config = GameConfig(n = 4, m = 4, firstMark = Mark.O)
        val state = playSequence(
            config = config,
            coords = listOf(
                0 to 0, // O
                0 to 1, // X
                1 to 1, // O
                0 to 2, // X
                2 to 2, // O
                0 to 3, // X
                3 to 3, // O wins (m = n = 4)
            ),
        )
        val won = state.status as GameStatus.Won
        assertEquals(Mark.O, won.winner)
        assertEquals(listOf(0 to 0, 1 to 1, 2 to 2, 3 to 3), won.line)
    }

    @Test
    fun winDetection_diagonalDownLeft_fromCorner() {
        val config = GameConfig(n = 5, m = 3, firstMark = Mark.O)
        // 右上角 (0,4) -> (1,3) -> (2,2) の左下斜め
        val state = playSequence(
            config = config,
            coords = listOf(
                0 to 4, // O
                0 to 0, // X
                1 to 3, // O
                0 to 1, // X
                2 to 2, // O wins
            ),
        )
        val won = state.status as GameStatus.Won
        assertEquals(Mark.O, won.winner)
        assertEquals(listOf(0 to 4, 1 to 3, 2 to 2), won.line)
    }

    @Test
    fun overlineRule_standardMode_highlightsAllConnectedStones() {
        // n=7, m=4, 通常ルール(m個以上で勝ち): O が (2,1),(2,2) と (2,4),(2,5) を先に置き、最後に間 (2,3) を埋めて5連を作る
        val config = GameConfig(n = 7, m = 4, firstMark = Mark.O, exactMatchOnly = false)
        val state = playSequence(
            config = config,
            coords = listOf(
                2 to 1, // O
                0 to 0, // X
                2 to 2, // O
                0 to 1, // X
                2 to 4, // O
                0 to 2, // X
                2 to 5, // O
                6 to 6, // X
                2 to 3, // O -> 5連 (m=4以上なので勝ち、全5マスがlineに入る)
            ),
        )
        val won = state.status as GameStatus.Won
        assertEquals(Mark.O, won.winner)
        assertEquals(
            listOf(2 to 1, 2 to 2, 2 to 3, 2 to 4, 2 to 5),
            won.line,
        )
    }

    @Test
    fun overlineRule_exactMatchOnly_rejectsFiveWhenMIsFour_andAcceptsExactFour() {
        val config = GameConfig(n = 7, m = 4, firstMark = Mark.O, exactMatchOnly = true)
        // O が間 (2,3) を埋めて横5連を作っても exactMatchOnly=true では勝ちにならない
        var state = playSequence(
            config = config,
            coords = listOf(
                2 to 1, // O
                0 to 0, // X
                2 to 2, // O
                0 to 1, // X
                2 to 4, // O
                0 to 2, // X
                2 to 5, // O
                6 to 6, // X
                2 to 3, // O -> 横5連になるが m=4 ちょうどではないため続行！
            ),
        )
        assertEquals(GameStatus.InProgress, state.status)
        assertEquals(Mark.X, state.currentMark)

        // 続けて X が (0,3) に置いてちょうど横4連 (0,0)..(0,3) を作ると X の勝ち
        state = GameRules.makeMove(state, 0, 3)
        val won = state.status as GameStatus.Won
        assertEquals(Mark.X, won.winner)
        assertEquals(listOf(0 to 0, 0 to 1, 0 to 2, 0 to 3), won.line)
    }

    @Test
    fun earlyMoveOptimization_skipsWinCheckBefore2mMinus1_andAfterUndo() {
        // m = 5 のとき 2m - 1 = 9 手目になるまで勝敗判定は一度も呼ばれない（仕様 7.2）
        val config = GameConfig(n = 10, m = 5, firstMark = Mark.O)
        var winCheckCalls = 0
        var state = GameRules.createInitialState(config)

        val eightMoves = listOf(
            0 to 0, 1 to 0,
            0 to 1, 1 to 1,
            0 to 2, 1 to 2,
            0 to 3, 1 to 3,
        )
        for ((r, c) in eightMoves) {
            state = GameRules.makeMove(state, r, c) { winCheckCalls++ }
        }
        assertEquals(8, state.history.size)
        assertEquals(0, winCheckCalls)

        // 9手目（2m - 1 = 9）で初めて勝敗判定が呼ばれる
        state = GameRules.makeMove(state, 5, 5) { winCheckCalls++ }
        assertEquals(9, state.history.size)
        assertEquals(1, winCheckCalls)

        // 2手戻して7手目に戻ると、再構築時にも勝敗判定は一度も呼ばれない
        var undoWinChecks = 0
        val undone = GameRules.undo(state, steps = 2) { undoWinChecks++ }
        assertEquals(7, undone.history.size)
        assertEquals(0, undoWinChecks)
    }

    @Test
    fun drawDetection_whenBoardIsFullWithoutWinner() {
        val config = GameConfig(n = 3, m = 3, firstMark = Mark.O)
        // O X O
        // O X X
        // X O O
        val state = playSequence(
            config = config,
            coords = listOf(
                0 to 0, // O
                0 to 1, // X
                0 to 2, // O
                1 to 1, // X
                1 to 0, // O
                2 to 0, // X
                2 to 1, // O
                1 to 2, // X
                2 to 2, // O -> 9手目引き分け
            ),
        )
        assertEquals(GameStatus.Draw, state.status)
    }

    @Test
    fun invalidInputs_occupiedCellAndMovesAfterGameOverAreIgnored() {
        val config = GameConfig(n = 3, m = 3, firstMark = Mark.O)
        var state = GameRules.createInitialState(config)
        state = GameRules.makeMove(state, 1, 1) // O
        val afterInvalidOccupied = GameRules.makeMove(state, 1, 1) // 既に埋まっているマス
        assertSame(state, afterInvalidOccupied)

        // O が勝つまで進める
        val finished = playSequence(
            config = config,
            coords = listOf(
                0 to 0, // O
                1 to 0, // X
                0 to 1, // O
                1 to 1, // X
                0 to 2, // O wins
            ),
        )
        assertTrue(finished.status is GameStatus.Won)
        val afterGameOverMove = GameRules.makeMove(finished, 2, 2)
        assertSame(finished, afterGameOverMove)
    }

    @Test
    fun undoAndCpuUndoSteps_workCorrectly() {
        val config = GameConfig(n = 5, m = 4, firstMark = Mark.O)
        val state = playSequence(
            config = config,
            coords = listOf(
                2 to 2, // O (人間)
                2 to 3, // X (CPU)
                1 to 2, // O (人間)
                3 to 2, // X (CPU)
            ),
        )
        assertEquals(1, GameRules.calculateUndoSteps(state, GameMode.LOCAL, Mark.O))
        assertEquals(2, GameRules.calculateUndoSteps(state, GameMode.CPU, Mark.O))

        val undoneCpu = GameRules.undo(state, steps = 2)
        assertEquals(2, undoneCpu.history.size)
        assertEquals(Mark.O, undoneCpu.currentMark)
        assertEquals(null, undoneCpu.board[1][2])
        assertEquals(null, undoneCpu.board[3][2])
        assertEquals(Mark.O, undoneCpu.board[2][2])
        assertEquals(Mark.X, undoneCpu.board[2][3])
    }

    @Test
    fun settingsNormalization_clampsMWhenExceedingN() {
        val normalized = GameSettings(n = 4, m = 7).normalized()
        assertEquals(4, normalized.n)
        assertEquals(4, normalized.m)
    }
}
