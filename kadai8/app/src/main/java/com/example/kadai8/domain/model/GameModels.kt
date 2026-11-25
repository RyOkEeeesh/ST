package com.example.kadai8.domain.model

enum class Mark {
    O,
    X,
    ;

    val opponent: Mark
        get() = if (this == O) X else O

    val symbol: String
        get() = if (this == O) "○" else "×"
}

enum class GameMode {
    LOCAL,
    CPU,
}

enum class FirstTurnOption {
    O,
    X,
    RANDOM,
}

enum class CpuDifficulty {
    EASY,
    NORMAL,
    HARD,
}

enum class GamePreset(val n: Int, val m: Int) {
    STANDARD_3X3(n = 3, m = 3),
    FIVE_BY_FOUR(n = 5, m = 4),
    GOMOKU_15X5(n = 15, m = 5),
    ;

    companion object {
        fun matching(n: Int, m: Int): GamePreset? = entries.firstOrNull { it.n == n && it.m == m }
    }
}

data class GameConfig(
    val n: Int = DEFAULT_BOARD_SIZE,
    val m: Int = DEFAULT_WIN_LENGTH,
    val firstMark: Mark = Mark.O,
    val exactMatchOnly: Boolean = false, // true: ちょうどm個のみ勝ち
) {
    init {
        require(n in MIN_BOARD_SIZE..MAX_BOARD_SIZE) {
            "Board size n must be between $MIN_BOARD_SIZE and $MAX_BOARD_SIZE, but was $n."
        }
        require(m in MIN_WIN_LENGTH..n) {
            "Win length m must be between $MIN_WIN_LENGTH and n ($n), but was $m."
        }
    }

    companion object {
        const val MIN_BOARD_SIZE = 3
        const val MAX_BOARD_SIZE = 15
        const val DEFAULT_BOARD_SIZE = 3
        const val MIN_WIN_LENGTH = 3
        const val DEFAULT_WIN_LENGTH = 3
    }
}

data class Move(
    val row: Int,
    val col: Int,
    val mark: Mark,
)

sealed interface GameStatus {
    data object InProgress : GameStatus
    data class Won(val winner: Mark, val line: List<Pair<Int, Int>>) : GameStatus
    data object Draw : GameStatus
}

data class GameState(
    val config: GameConfig,
    val board: List<List<Mark?>>,
    val currentMark: Mark,
    val history: List<Move>,
    val status: GameStatus,
) {
    val lastMove: Move?
        get() = history.lastOrNull()
}

data class GameSettings(
    val n: Int = GameConfig.DEFAULT_BOARD_SIZE,
    val m: Int = GameConfig.DEFAULT_WIN_LENGTH,
    val firstTurnOption: FirstTurnOption = FirstTurnOption.O,
    val exactMatchOnly: Boolean = false,
    val playerMark: Mark = Mark.O,
    val cpuDifficulty: CpuDifficulty = CpuDifficulty.NORMAL,
    val soundEnabled: Boolean = true,
    val hapticsEnabled: Boolean = true,
) {
    fun normalized(): GameSettings {
        val clampedN = n.coerceIn(GameConfig.MIN_BOARD_SIZE, GameConfig.MAX_BOARD_SIZE)
        val clampedM = m.coerceIn(GameConfig.MIN_WIN_LENGTH, clampedN)
        return copy(n = clampedN, m = clampedM)
    }
}

data class RecordCount(
    val wins: Int = 0,
    val losses: Int = 0,
    val draws: Int = 0,
) {
    val total: Int
        get() = wins + losses + draws
}

data class LocalRecordCount(
    val oWins: Int = 0,
    val xWins: Int = 0,
    val draws: Int = 0,
) {
    val total: Int
        get() = oWins + xWins + draws
}

data class MatchStats(
    val local: LocalRecordCount = LocalRecordCount(),
    val cpuEasy: RecordCount = RecordCount(),
    val cpuNormal: RecordCount = RecordCount(),
    val cpuHard: RecordCount = RecordCount(),
) {
    fun forDifficulty(difficulty: CpuDifficulty): RecordCount = when (difficulty) {
        CpuDifficulty.EASY -> cpuEasy
        CpuDifficulty.NORMAL -> cpuNormal
        CpuDifficulty.HARD -> cpuHard
    }
}
