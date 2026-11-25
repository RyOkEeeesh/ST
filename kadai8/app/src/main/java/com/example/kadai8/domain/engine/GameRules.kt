package com.example.kadai8.domain.engine

import com.example.kadai8.domain.model.GameConfig
import com.example.kadai8.domain.model.GameMode
import com.example.kadai8.domain.model.GameState
import com.example.kadai8.domain.model.GameStatus
import com.example.kadai8.domain.model.Mark
import com.example.kadai8.domain.model.Move

/**
 * Android非依存の純粋関数によるゲームロジック実装。
 */
object GameRules {

    private val DIRECTIONS: List<Pair<Int, Int>> = listOf(
        0 to 1,   // 横
        1 to 0,   // 縦
        1 to 1,   // 右下斜め
        1 to -1,  // 左下斜め
    )

    fun createInitialState(config: GameConfig): GameState {
        val emptyBoard = List(config.n) { List<Mark?>(config.n) { null } }
        return GameState(
            config = config,
            board = emptyBoard,
            currentMark = config.firstMark,
            history = emptyList(),
            status = GameStatus.InProgress,
        )
    }

    /**
     * 先手が m 個目の石を置くのは全体の 2m - 1 手目のため、それ未満では勝敗判定を行わない。
     */
    fun shouldCheckWin(moveCount: Int, m: Int): Boolean = moveCount >= 2 * m - 1

    /**
     * 指定マスへ現在の手番の石を置いた新しい [GameState] を返す。
     * 不正な手（ゲーム終了後、盤面外、既に石があるマス）の場合は元の [state] をそのまま返す。
     */
    fun makeMove(
        state: GameState,
        row: Int,
        col: Int,
        onWinCheckInvoked: (() -> Unit)? = null,
    ): GameState {
        if (state.status != GameStatus.InProgress) return state
        val n = state.config.n
        if (row !in 0 until n || col !in 0 until n) return state
        if (state.board[row][col] != null) return state

        val placedMark = state.currentMark
        val move = Move(row = row, col = col, mark = placedMark)
        val newBoard = state.board.mapIndexed { r, rowList ->
            if (r != row) {
                rowList
            } else {
                rowList.mapIndexed { c, cell -> if (c == col) placedMark else cell }
            }
        }
        val newHistory = state.history + move
        val moveCount = newHistory.size

        val wonStatus = if (shouldCheckWin(moveCount = moveCount, m = state.config.m)) {
            onWinCheckInvoked?.invoke()
            checkWinAt(board = newBoard, config = state.config, lastMove = move)
        } else {
            null
        }

        val newStatus = when {
            wonStatus != null -> wonStatus
            moveCount >= n * n -> GameStatus.Draw
            else -> GameStatus.InProgress
        }

        val nextMark = if (newStatus == GameStatus.InProgress) {
            placedMark.opponent
        } else {
            placedMark
        }

        return GameState(
            config = state.config,
            board = newBoard,
            currentMark = nextMark,
            history = newHistory,
            status = newStatus,
        )
    }

    /**
     * 直前に置かれたマス [lastMove] を起点として 4 方向を走査し、勝利条件を満たしていれば [GameStatus.Won] を返す。
     * 計算量は 1 手あたり O(m)（通常ルール時のハイライト収集を含めても最大 O(n)）。
     */
    fun checkWinAt(
        board: List<List<Mark?>>,
        config: GameConfig,
        lastMove: Move,
    ): GameStatus.Won? {
        val n = config.n
        val m = config.m
        val mark = lastMove.mark

        for ((dr, dc) in DIRECTIONS) {
            val negativeCells = mutableListOf<Pair<Int, Int>>()
            var r = lastMove.row - dr
            var c = lastMove.col - dc
            while (r in 0 until n && c in 0 until n && board[r][c] == mark) {
                negativeCells.add(r to c)
                r -= dr
                c -= dc
            }

            val positiveCells = mutableListOf<Pair<Int, Int>>()
            r = lastMove.row + dr
            c = lastMove.col + dc
            while (r in 0 until n && c in 0 until n && board[r][c] == mark) {
                positiveCells.add(r to c)
                r += dr
                c += dc
            }

            val contiguousCount = 1 + negativeCells.size + positiveCells.size
            val isWinningLine = if (config.exactMatchOnly) {
                contiguousCount == m
            } else {
                contiguousCount >= m
            }

            if (isWinningLine) {
                val orderedLine = buildList(contiguousCount) {
                    for (i in negativeCells.indices.reversed()) {
                        add(negativeCells[i])
                    }
                    add(lastMove.row to lastMove.col)
                    addAll(positiveCells)
                }
                return GameStatus.Won(winner = mark, line = orderedLine)
            }
        }
        return null
    }

    /**
     * 履歴を [steps] 手分巻き戻した新しい [GameState] を返す。
     */
    fun undo(
        state: GameState,
        steps: Int = 1,
        onWinCheckInvoked: (() -> Unit)? = null,
    ): GameState {
        if (steps <= 0 || state.history.isEmpty()) return state
        val remainingCount = (state.history.size - steps).coerceAtLeast(0)
        return reconstructState(
            config = state.config,
            history = state.history.take(remainingCount),
            onWinCheckInvoked = onWinCheckInvoked,
        )
    }

    /**
     * 対戦モードに応じた「ひとつ戻す」の手数を返す。
     * ローカル対戦では 1 手、CPU対戦では自分の手とCPUの手の 2 手分を基本とする。
     */
    fun calculateUndoSteps(
        state: GameState,
        gameMode: GameMode,
        playerMark: Mark,
    ): Int {
        if (state.history.isEmpty()) return 0
        return when (gameMode) {
            GameMode.LOCAL -> 1
            GameMode.CPU -> {
                if (state.history.none { it.mark == playerMark }) {
                    0
                } else if (state.history.last().mark != playerMark) {
                    if (state.history.size >= 2) 2 else 0
                } else {
                    1
                }
            }
        }
    }

    /**
     * [config] と手の列 [history] のみから盤面状態を完全に再構築する（SavedStateHandle 復元および Undo 用）。
     */
    fun reconstructState(
        config: GameConfig,
        history: List<Move>,
        onWinCheckInvoked: (() -> Unit)? = null,
    ): GameState {
        var current = createInitialState(config)
        for (move in history) {
            if (current.status != GameStatus.InProgress) break
            if (move.mark != current.currentMark) break
            current = makeMove(
                state = current,
                row = move.row,
                col = move.col,
                onWinCheckInvoked = onWinCheckInvoked,
            )
        }
        return current
    }
}
