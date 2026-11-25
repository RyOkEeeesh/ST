package com.example.kadai8.ui.game

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.CreationExtras
import com.example.kadai8.domain.cpu.CpuPlayer
import com.example.kadai8.domain.cpu.CpuPlayerFactory
import com.example.kadai8.domain.engine.GameRules
import com.example.kadai8.domain.model.CpuDifficulty
import com.example.kadai8.domain.model.FirstTurnOption
import com.example.kadai8.domain.model.GameConfig
import com.example.kadai8.domain.model.GameMode
import com.example.kadai8.domain.model.GameState
import com.example.kadai8.domain.model.GameStatus
import com.example.kadai8.domain.model.Mark
import com.example.kadai8.domain.model.Move
import com.example.kadai8.domain.repository.CpuMatchOutcome
import com.example.kadai8.domain.repository.GamePreferencesRepository
import com.example.kadai8.ui.feedback.FeedbackEvent
import kotlin.random.Random
import kotlin.time.TimeSource
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class LeaveDestination {
    SETTINGS,
    HOME,
}

data class GameUiState(
    val gameMode: GameMode,
    val firstTurnOption: FirstTurnOption,
    val playerMark: Mark,
    val cpuDifficulty: CpuDifficulty,
    val gameState: GameState,
    val isCpuThinking: Boolean = false,
    val showResultDialog: Boolean = false,
    val showRestartConfirmDialog: Boolean = false,
    val pendingLeaveDestination: LeaveDestination? = null,
    val soundEnabled: Boolean = true,
    val hapticsEnabled: Boolean = true,
) {
    val canUndo: Boolean
        get() = !isCpuThinking &&
            gameState.status == GameStatus.InProgress &&
            GameRules.calculateUndoSteps(
                state = gameState,
                gameMode = gameMode,
                playerMark = playerMark,
            ) > 0

    val canTapBoard: Boolean
        get() = !isCpuThinking &&
            gameState.status == GameStatus.InProgress &&
            (gameMode == GameMode.LOCAL || gameState.currentMark == playerMark)
}

sealed interface GameUiEvent {
    data class CellTapped(val row: Int, val col: Int) : GameUiEvent
    data object UndoClicked : GameUiEvent
    data object RestartClicked : GameUiEvent
    data object ConfirmRestart : GameUiEvent
    data object CancelRestart : GameUiEvent
    data object PlayAgainFromResult : GameUiEvent
    data object DismissResultDialog : GameUiEvent
    data object ShowResultDialog : GameUiEvent
    data class RequestLeave(val destination: LeaveDestination) : GameUiEvent
    data object ConfirmLeave : GameUiEvent
    data object CancelLeave : GameUiEvent
    data object ToggleSound : GameUiEvent
}

sealed interface GameSideEffect {
    data class Feedback(val event: FeedbackEvent) : GameSideEffect
    data class NavigateOut(val destination: LeaveDestination) : GameSideEffect
}

class GameViewModel(
    private val savedStateHandle: SavedStateHandle,
    private val repository: GamePreferencesRepository,
    private val cpuPlayerProvider: (CpuDifficulty) -> CpuPlayer = { CpuPlayerFactory.create(it) },
    private val minCpuDelayMs: Long = DEFAULT_MIN_CPU_DELAY_MS,
    private val random: Random = Random.Default,
) : ViewModel() {

    private val gameMode: GameMode = savedStateHandle.get<String>(ARG_MODE)
        ?.let { runCatching { GameMode.valueOf(it) }.getOrNull() }
        ?: GameMode.LOCAL

    private val initialN: Int = (savedStateHandle.get<Int>(ARG_N) ?: GameConfig.DEFAULT_BOARD_SIZE)
        .coerceIn(GameConfig.MIN_BOARD_SIZE, GameConfig.MAX_BOARD_SIZE)

    private val initialM: Int = (savedStateHandle.get<Int>(ARG_M) ?: GameConfig.DEFAULT_WIN_LENGTH)
        .coerceIn(GameConfig.MIN_WIN_LENGTH, initialN)

    private val firstTurnOption: FirstTurnOption = savedStateHandle.get<String>(ARG_FIRST_TURN)
        ?.let { runCatching { FirstTurnOption.valueOf(it) }.getOrNull() }
        ?: FirstTurnOption.O

    private val exactMatchOnly: Boolean = savedStateHandle.get<Boolean>(ARG_EXACT_MATCH) ?: false

    private val playerMark: Mark = savedStateHandle.get<String>(ARG_PLAYER_MARK)
        ?.let { runCatching { Mark.valueOf(it) }.getOrNull() }
        ?: Mark.O

    private val cpuDifficulty: CpuDifficulty = savedStateHandle.get<String>(ARG_CPU_DIFFICULTY)
        ?.let { runCatching { CpuDifficulty.valueOf(it) }.getOrNull() }
        ?: CpuDifficulty.NORMAL

    private var statsRecorded: Boolean = savedStateHandle.get<Boolean>(KEY_STATS_RECORDED) ?: false
    private var cpuJob: Job? = null

    private val _sideEffects = Channel<GameSideEffect>(Channel.BUFFERED)
    val sideEffects: Flow<GameSideEffect> = _sideEffects.receiveAsFlow()

    private val _uiState: MutableStateFlow<GameUiState>

    val uiState: StateFlow<GameUiState>
        get() = _uiState.asStateFlow()

    init {
        val restoredState = restoreOrCreateInitialState()
        val resultDismissed = savedStateHandle.get<Boolean>(KEY_RESULT_DISMISSED) ?: false
        val showResult = restoredState.status != GameStatus.InProgress && !resultDismissed

        _uiState = MutableStateFlow(
            GameUiState(
                gameMode = gameMode,
                firstTurnOption = firstTurnOption,
                playerMark = playerMark,
                cpuDifficulty = cpuDifficulty,
                gameState = restoredState,
                showResultDialog = showResult,
            ),
        )

        persistStateToHandle(restoredState)

        viewModelScope.launch {
            repository.settingsFlow.collect { prefs ->
                _uiState.update { state ->
                    state.copy(
                        soundEnabled = prefs.soundEnabled,
                        hapticsEnabled = prefs.hapticsEnabled,
                    )
                }
            }
        }

        triggerCpuTurnIfNeeded()
    }

    fun onEvent(event: GameUiEvent) {
        when (event) {
            is GameUiEvent.CellTapped -> handleCellTap(event.row, event.col)
            GameUiEvent.UndoClicked -> handleUndo()
            GameUiEvent.RestartClicked -> {
                _uiState.update { it.copy(showRestartConfirmDialog = true) }
            }
            GameUiEvent.CancelRestart -> {
                _uiState.update { it.copy(showRestartConfirmDialog = false) }
            }
            GameUiEvent.ConfirmRestart -> {
                _uiState.update { it.copy(showRestartConfirmDialog = false) }
                resetBoard()
            }
            GameUiEvent.PlayAgainFromResult -> {
                resetBoard()
            }
            GameUiEvent.DismissResultDialog -> {
                savedStateHandle[KEY_RESULT_DISMISSED] = true
                _uiState.update { it.copy(showResultDialog = false) }
            }
            GameUiEvent.ShowResultDialog -> {
                if (_uiState.value.gameState.status != GameStatus.InProgress) {
                    savedStateHandle[KEY_RESULT_DISMISSED] = false
                    _uiState.update { it.copy(showResultDialog = true) }
                }
            }
            is GameUiEvent.RequestLeave -> {
                val current = _uiState.value
                if (current.gameState.status == GameStatus.InProgress) {
                    _uiState.update { it.copy(pendingLeaveDestination = event.destination) }
                } else {
                    cpuJob?.cancel()
                    _sideEffects.trySend(GameSideEffect.NavigateOut(event.destination))
                }
            }
            GameUiEvent.CancelLeave -> {
                _uiState.update { it.copy(pendingLeaveDestination = null) }
            }
            GameUiEvent.ConfirmLeave -> {
                val destination = _uiState.value.pendingLeaveDestination ?: LeaveDestination.HOME
                cpuJob?.cancel()
                _uiState.update {
                    it.copy(pendingLeaveDestination = null, isCpuThinking = false)
                }
                _sideEffects.trySend(GameSideEffect.NavigateOut(destination))
            }
            GameUiEvent.ToggleSound -> {
                val nextSound = !_uiState.value.soundEnabled
                _uiState.update { it.copy(soundEnabled = nextSound) }
                viewModelScope.launch {
                    repository.settingsFlow.firstOrNull()?.let { existing ->
                        repository.updateSettings(existing.copy(soundEnabled = nextSound))
                    }
                }
            }
        }
    }

    private fun handleCellTap(row: Int, col: Int) {
        val current = _uiState.value
        if (!current.canTapBoard) return
        applyMoveInternal(row = row, col = col)
    }

    private fun applyMoveInternal(row: Int, col: Int) {
        val previousState = _uiState.value.gameState
        val nextState = GameRules.makeMove(state = previousState, row = row, col = col)
        if (nextState === previousState) return

        persistStateToHandle(nextState)

        val gameFinished = nextState.status != GameStatus.InProgress
        if (gameFinished) {
            savedStateHandle[KEY_RESULT_DISMISSED] = false
        }

        _uiState.update { state ->
            state.copy(
                gameState = nextState,
                isCpuThinking = false,
                showResultDialog = if (gameFinished) true else state.showResultDialog,
            )
        }

        when (val status = nextState.status) {
            GameStatus.InProgress -> {
                _sideEffects.trySend(GameSideEffect.Feedback(FeedbackEvent.MOVE_PLACED))
                triggerCpuTurnIfNeeded()
            }
            is GameStatus.Won -> {
                _sideEffects.trySend(GameSideEffect.Feedback(FeedbackEvent.GAME_WON))
                recordMatchOutcomeIfNeeded(status)
            }
            GameStatus.Draw -> {
                _sideEffects.trySend(GameSideEffect.Feedback(FeedbackEvent.GAME_DRAW))
                recordMatchOutcomeIfNeeded(status)
            }
        }
    }

    private fun handleUndo() {
        val current = _uiState.value
        if (!current.canUndo) return
        cpuJob?.cancel()
        cpuJob = null

        val steps = GameRules.calculateUndoSteps(
            state = current.gameState,
            gameMode = current.gameMode,
            playerMark = current.playerMark,
        )
        if (steps <= 0) return

        val undoneState = GameRules.undo(state = current.gameState, steps = steps)
        persistStateToHandle(undoneState)
        _uiState.update {
            it.copy(
                gameState = undoneState,
                isCpuThinking = false,
                showResultDialog = false,
            )
        }
        _sideEffects.trySend(GameSideEffect.Feedback(FeedbackEvent.UNDO))
    }

    private fun resetBoard() {
        cpuJob?.cancel()
        cpuJob = null
        statsRecorded = false
        savedStateHandle[KEY_STATS_RECORDED] = false
        savedStateHandle[KEY_RESULT_DISMISSED] = false

        val freshConfig = GameConfig(
            n = initialN,
            m = initialM,
            firstMark = resolveFirstMark(firstTurnOption),
            exactMatchOnly = exactMatchOnly,
        )
        val freshState = GameRules.createInitialState(freshConfig)
        persistStateToHandle(freshState)

        _uiState.update {
            it.copy(
                gameState = freshState,
                isCpuThinking = false,
                showResultDialog = false,
                showRestartConfirmDialog = false,
            )
        }

        triggerCpuTurnIfNeeded()
    }

    private fun triggerCpuTurnIfNeeded() {
        cpuJob?.cancel()
        cpuJob = null

        val current = _uiState.value
        if (current.gameMode != GameMode.CPU) return
        if (current.gameState.status != GameStatus.InProgress) return
        if (current.gameState.currentMark == current.playerMark) return

        _uiState.update { it.copy(isCpuThinking = true) }
        val targetState = current.gameState
        val cpuPlayer = cpuPlayerProvider(current.cpuDifficulty)

        cpuJob = viewModelScope.launch {
            try {
                val startTime = TimeSource.Monotonic.markNow()
                val chosenMove = cpuPlayer.chooseMove(targetState)
                val elapsedMs = startTime.elapsedNow().inWholeMilliseconds
                val remainingDelay = (minCpuDelayMs - elapsedMs).coerceAtLeast(0L)
                if (remainingDelay > 0L) {
                    delay(remainingDelay)
                }
                ensureActive()
                applyMoveInternal(row = chosenMove.row, col = chosenMove.col)
            } catch (e: CancellationException) {
                throw e
            }
        }
    }

    private fun recordMatchOutcomeIfNeeded(status: GameStatus) {
        if (statsRecorded) return
        statsRecorded = true
        savedStateHandle[KEY_STATS_RECORDED] = true

        viewModelScope.launch {
            when (gameMode) {
                GameMode.LOCAL -> {
                    val winner = (status as? GameStatus.Won)?.winner
                    repository.recordLocalResult(winner = winner)
                }
                GameMode.CPU -> {
                    val outcome = when (status) {
                        is GameStatus.Won -> {
                            if (status.winner == playerMark) {
                                CpuMatchOutcome.PLAYER_WIN
                            } else {
                                CpuMatchOutcome.CPU_WIN
                            }
                        }
                        GameStatus.Draw -> CpuMatchOutcome.DRAW
                        GameStatus.InProgress -> return@launch
                    }
                    repository.recordCpuResult(difficulty = cpuDifficulty, outcome = outcome)
                }
            }
        }
    }

    private fun resolveFirstMark(option: FirstTurnOption): Mark = when (option) {
        FirstTurnOption.O -> Mark.O
        FirstTurnOption.X -> Mark.X
        FirstTurnOption.RANDOM -> if (random.nextBoolean()) Mark.O else Mark.X
    }

    private fun restoreOrCreateInitialState(): GameState {
        val savedFirstMarkName = savedStateHandle.get<String>(KEY_SAVED_FIRST_MARK)
        if (savedFirstMarkName != null) {
            val n = (savedStateHandle.get<Int>(KEY_SAVED_N) ?: initialN)
                .coerceIn(GameConfig.MIN_BOARD_SIZE, GameConfig.MAX_BOARD_SIZE)
            val m = (savedStateHandle.get<Int>(KEY_SAVED_M) ?: initialM)
                .coerceIn(GameConfig.MIN_WIN_LENGTH, n)
            val firstMark = runCatching { Mark.valueOf(savedFirstMarkName) }.getOrDefault(Mark.O)
            val exact = savedStateHandle.get<Boolean>(KEY_SAVED_EXACT) ?: exactMatchOnly
            val config = GameConfig(
                n = n,
                m = m,
                firstMark = firstMark,
                exactMatchOnly = exact,
            )
            val packedHistory = savedStateHandle.get<IntArray>(KEY_SAVED_HISTORY) ?: IntArray(0)
            val moves = decodeHistory(packedHistory)
            return GameRules.reconstructState(config = config, history = moves)
        }

        val config = GameConfig(
            n = initialN,
            m = initialM,
            firstMark = resolveFirstMark(firstTurnOption),
            exactMatchOnly = exactMatchOnly,
        )
        return GameRules.createInitialState(config)
    }

    /**
     * 仕様 9.3: 画面回転・プロセス再生成に備え、config と history のみを SavedStateHandle に保存する。
     */
    private fun persistStateToHandle(state: GameState) {
        savedStateHandle[KEY_SAVED_N] = state.config.n
        savedStateHandle[KEY_SAVED_M] = state.config.m
        savedStateHandle[KEY_SAVED_FIRST_MARK] = state.config.firstMark.name
        savedStateHandle[KEY_SAVED_EXACT] = state.config.exactMatchOnly
        savedStateHandle[KEY_SAVED_HISTORY] = encodeHistory(state.history)
    }

    override fun onCleared() {
        cpuJob?.cancel()
        super.onCleared()
    }

    companion object {
        const val ARG_MODE = "mode"
        const val ARG_N = "n"
        const val ARG_M = "m"
        const val ARG_FIRST_TURN = "firstTurn"
        const val ARG_EXACT_MATCH = "exactMatch"
        const val ARG_PLAYER_MARK = "playerMark"
        const val ARG_CPU_DIFFICULTY = "cpuDifficulty"

        internal const val KEY_SAVED_N = "saved_config_n"
        internal const val KEY_SAVED_M = "saved_config_m"
        internal const val KEY_SAVED_FIRST_MARK = "saved_config_first_mark"
        internal const val KEY_SAVED_EXACT = "saved_config_exact"
        internal const val KEY_SAVED_HISTORY = "saved_history_packed"
        private const val KEY_STATS_RECORDED = "saved_stats_recorded"
        private const val KEY_RESULT_DISMISSED = "saved_result_dismissed"

        const val DEFAULT_MIN_CPU_DELAY_MS = 420L

        internal fun encodeHistory(history: List<Move>): IntArray {
            val packed = IntArray(history.size)
            for (i in history.indices) {
                val move = history[i]
                val markBits = if (move.mark == Mark.O) 1 else 2
                packed[i] = ((move.row and 0xFF) shl 16) or
                    ((move.col and 0xFF) shl 8) or
                    markBits
            }
            return packed
        }

        internal fun decodeHistory(packed: IntArray): List<Move> {
            return List(packed.size) { index ->
                val value = packed[index]
                val row = (value ushr 16) and 0xFF
                val col = (value ushr 8) and 0xFF
                val mark = if ((value and 0xFF) == 1) Mark.O else Mark.X
                Move(row = row, col = col, mark = mark)
            }
        }

        fun provideFactory(
            repository: GamePreferencesRepository,
            cpuPlayerProvider: (CpuDifficulty) -> CpuPlayer = { CpuPlayerFactory.create(it) },
            minCpuDelayMs: Long = DEFAULT_MIN_CPU_DELAY_MS,
        ): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(
                modelClass: Class<T>,
                extras: CreationExtras,
            ): T {
                val savedStateHandle = extras.createSavedStateHandle()
                return GameViewModel(
                    savedStateHandle = savedStateHandle,
                    repository = repository,
                    cpuPlayerProvider = cpuPlayerProvider,
                    minCpuDelayMs = minCpuDelayMs,
                ) as T
            }
        }
    }
}
