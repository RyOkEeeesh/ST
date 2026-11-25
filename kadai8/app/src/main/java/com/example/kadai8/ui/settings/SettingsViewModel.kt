package com.example.kadai8.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.kadai8.domain.model.CpuDifficulty
import com.example.kadai8.domain.model.FirstTurnOption
import com.example.kadai8.domain.model.GameConfig
import com.example.kadai8.domain.model.GameMode
import com.example.kadai8.domain.model.GamePreset
import com.example.kadai8.domain.model.GameSettings
import com.example.kadai8.domain.model.Mark
import com.example.kadai8.domain.repository.GamePreferencesRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class SettingsUiState(
    val gameMode: GameMode = GameMode.LOCAL,
    val settings: GameSettings = GameSettings(),
    val isLoaded: Boolean = false,
) {
    val activePreset: GamePreset?
        get() = GamePreset.matching(n = settings.n, m = settings.m)
}

sealed interface SettingsUiEvent {
    data class SelectPreset(val preset: GamePreset) : SettingsUiEvent
    data class ChangeBoardSize(val n: Int) : SettingsUiEvent
    data class ChangeWinLength(val m: Int) : SettingsUiEvent
    data class ChangeFirstTurn(val option: FirstTurnOption) : SettingsUiEvent
    data class ChangeExactMatchOnly(val exactMatchOnly: Boolean) : SettingsUiEvent
    data class ChangePlayerMark(val mark: Mark) : SettingsUiEvent
    data class ChangeCpuDifficulty(val difficulty: CpuDifficulty) : SettingsUiEvent
    data class ChangeSoundEnabled(val enabled: Boolean) : SettingsUiEvent
    data class ChangeHapticsEnabled(val enabled: Boolean) : SettingsUiEvent
}

class SettingsViewModel(
    gameMode: GameMode,
    private val repository: GamePreferencesRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(SettingsUiState(gameMode = gameMode))
    val uiState: StateFlow<SettingsUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            val saved = repository.settingsFlow.first()
            _uiState.update { current ->
                current.copy(
                    settings = saved.normalized(),
                    isLoaded = true,
                )
            }
        }
    }

    fun onEvent(event: SettingsUiEvent) {
        val current = _uiState.value.settings
        val updated = when (event) {
            is SettingsUiEvent.SelectPreset -> {
                current.copy(n = event.preset.n, m = event.preset.m)
            }
            is SettingsUiEvent.ChangeBoardSize -> {
                val newN = event.n.coerceIn(GameConfig.MIN_BOARD_SIZE, GameConfig.MAX_BOARD_SIZE)
                // n を下げたとき m が n を超える場合は m を自動で n に丸める（仕様 3.4）
                val newM = minOf(current.m, newN).coerceAtLeast(GameConfig.MIN_WIN_LENGTH)
                current.copy(n = newN, m = newM)
            }
            is SettingsUiEvent.ChangeWinLength -> {
                val newM = event.m.coerceIn(GameConfig.MIN_WIN_LENGTH, current.n)
                current.copy(m = newM)
            }
            is SettingsUiEvent.ChangeFirstTurn -> {
                current.copy(firstTurnOption = event.option)
            }
            is SettingsUiEvent.ChangeExactMatchOnly -> {
                current.copy(exactMatchOnly = event.exactMatchOnly)
            }
            is SettingsUiEvent.ChangePlayerMark -> {
                current.copy(playerMark = event.mark)
            }
            is SettingsUiEvent.ChangeCpuDifficulty -> {
                current.copy(cpuDifficulty = event.difficulty)
            }
            is SettingsUiEvent.ChangeSoundEnabled -> {
                current.copy(soundEnabled = event.enabled)
            }
            is SettingsUiEvent.ChangeHapticsEnabled -> {
                current.copy(hapticsEnabled = event.enabled)
            }
        }.normalized()

        _uiState.update { it.copy(settings = updated) }
        viewModelScope.launch {
            repository.updateSettings(updated)
        }
    }

    suspend fun persistNow() {
        repository.updateSettings(_uiState.value.settings)
    }

    companion object {
        fun provideFactory(
            gameMode: GameMode,
            repository: GamePreferencesRepository,
        ): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                return SettingsViewModel(gameMode = gameMode, repository = repository) as T
            }
        }
    }
}
