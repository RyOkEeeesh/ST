package com.example.kadai8.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.kadai8.domain.model.MatchStats
import com.example.kadai8.domain.repository.GamePreferencesRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class HomeUiState(
    val stats: MatchStats = MatchStats(),
    val showStatsDialog: Boolean = false,
    val showResetConfirmDialog: Boolean = false,
)

sealed interface HomeUiEvent {
    data object OpenStatsDialog : HomeUiEvent
    data object DismissStatsDialog : HomeUiEvent
    data object RequestResetStats : HomeUiEvent
    data object CancelResetStats : HomeUiEvent
    data object ConfirmResetStats : HomeUiEvent
}

class HomeViewModel(
    private val repository: GamePreferencesRepository,
) : ViewModel() {

    private val showStatsDialog = MutableStateFlow(false)
    private val showResetConfirmDialog = MutableStateFlow(false)

    val uiState: StateFlow<HomeUiState> = combine(
        repository.statsFlow,
        showStatsDialog,
        showResetConfirmDialog,
    ) { stats, statsDialog, resetDialog ->
        HomeUiState(
            stats = stats,
            showStatsDialog = statsDialog,
            showResetConfirmDialog = resetDialog,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = HomeUiState(),
    )

    fun onEvent(event: HomeUiEvent) {
        when (event) {
            HomeUiEvent.OpenStatsDialog -> showStatsDialog.value = true
            HomeUiEvent.DismissStatsDialog -> {
                showStatsDialog.value = false
                showResetConfirmDialog.value = false
            }
            HomeUiEvent.RequestResetStats -> showResetConfirmDialog.value = true
            HomeUiEvent.CancelResetStats -> showResetConfirmDialog.value = false
            HomeUiEvent.ConfirmResetStats -> {
                showResetConfirmDialog.value = false
                viewModelScope.launch {
                    repository.resetStats()
                }
            }
        }
    }

    companion object {
        fun provideFactory(repository: GamePreferencesRepository): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return HomeViewModel(repository) as T
                }
            }
    }
}
