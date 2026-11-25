package com.example.kadai8.ui

import androidx.lifecycle.SavedStateHandle
import com.example.kadai8.data.InMemoryGamePreferencesRepository
import com.example.kadai8.domain.model.GameMode
import com.example.kadai8.domain.model.GameStatus
import com.example.kadai8.domain.model.Mark
import com.example.kadai8.ui.game.GameUiEvent
import com.example.kadai8.ui.game.GameViewModel
import com.example.kadai8.ui.settings.SettingsUiEvent
import com.example.kadai8.ui.settings.SettingsViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ViewModelTest {

    private val testDispatcher = UnconfinedTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun settingsViewModel_autoClampsMWhenNDecreases_andPersistsSettings() = runTest {
        val repository = InMemoryGamePreferencesRepository()
        val viewModel = SettingsViewModel(gameMode = GameMode.LOCAL, repository = repository)

        viewModel.onEvent(SettingsUiEvent.ChangeBoardSize(10))
        viewModel.onEvent(SettingsUiEvent.ChangeWinLength(7))
        assertEquals(10, viewModel.uiState.value.settings.n)
        assertEquals(7, viewModel.uiState.value.settings.m)

        // n を 5 に下げると m=7 は自動で 5 に丸められる（仕様 3.4）
        viewModel.onEvent(SettingsUiEvent.ChangeBoardSize(5))
        assertEquals(5, viewModel.uiState.value.settings.n)
        assertEquals(5, viewModel.uiState.value.settings.m)

        // DataStore相当リポジトリにも保存されていること
        val persisted = repository.settingsFlow.first()
        assertEquals(5, persisted.n)
        assertEquals(5, persisted.m)
    }

    @Test
    fun gameViewModel_restoresBoardAndTurnFromSavedStateHandle() = runTest {
        val repository = InMemoryGamePreferencesRepository()
        val handle = SavedStateHandle(
            mapOf(
                GameViewModel.ARG_MODE to GameMode.LOCAL.name,
                GameViewModel.ARG_N to 4,
                GameViewModel.ARG_M to 3,
            ),
        )

        val firstVm = GameViewModel(
            savedStateHandle = handle,
            repository = repository,
            minCpuDelayMs = 0L,
        )
        firstVm.onEvent(GameUiEvent.CellTapped(0, 0)) // O
        firstVm.onEvent(GameUiEvent.CellTapped(1, 1)) // X
        firstVm.onEvent(GameUiEvent.CellTapped(0, 1)) // O

        // 同じ SavedStateHandle からプロセス再生成を模擬（仕様 9.3）
        val recreatedVm = GameViewModel(
            savedStateHandle = handle,
            repository = repository,
            minCpuDelayMs = 0L,
        )
        val restoredState = recreatedVm.uiState.value.gameState
        assertEquals(3, restoredState.history.size)
        assertEquals(Mark.X, restoredState.currentMark)
        assertEquals(Mark.O, restoredState.board[0][0])
        assertEquals(Mark.X, restoredState.board[1][1])
        assertEquals(Mark.O, restoredState.board[0][1])
        assertEquals(GameStatus.InProgress, restoredState.status)

        // 復元後もそのまま対局を続行して勝敗判定できること
        recreatedVm.onEvent(GameUiEvent.CellTapped(2, 2)) // X
        recreatedVm.onEvent(GameUiEvent.CellTapped(0, 2)) // O wins!
        assertTrue(recreatedVm.uiState.value.gameState.status is GameStatus.Won)
        assertTrue(recreatedVm.uiState.value.showResultDialog)
    }
}
