package com.example.kadai8.data

import com.example.kadai8.domain.model.CpuDifficulty
import com.example.kadai8.domain.model.GameSettings
import com.example.kadai8.domain.model.Mark
import com.example.kadai8.domain.model.MatchStats
import com.example.kadai8.domain.repository.CpuMatchOutcome
import com.example.kadai8.domain.repository.GamePreferencesRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/**
 * テストおよびCompose Preview用のインメモリ実装。
 */
class InMemoryGamePreferencesRepository(
    initialSettings: GameSettings = GameSettings(),
    initialStats: MatchStats = MatchStats(),
) : GamePreferencesRepository {

    private val _settingsFlow = MutableStateFlow(initialSettings.normalized())
    private val _statsFlow = MutableStateFlow(initialStats)

    override val settingsFlow: Flow<GameSettings> = _settingsFlow.asStateFlow()
    override val statsFlow: Flow<MatchStats> = _statsFlow.asStateFlow()

    override suspend fun updateSettings(settings: GameSettings) {
        _settingsFlow.value = settings.normalized()
    }

    override suspend fun recordLocalResult(winner: Mark?) {
        _statsFlow.update { current ->
            val local = current.local
            val updated = when (winner) {
                Mark.O -> local.copy(oWins = local.oWins + 1)
                Mark.X -> local.copy(xWins = local.xWins + 1)
                null -> local.copy(draws = local.draws + 1)
            }
            current.copy(local = updated)
        }
    }

    override suspend fun recordCpuResult(difficulty: CpuDifficulty, outcome: CpuMatchOutcome) {
        _statsFlow.update { current ->
            val target = current.forDifficulty(difficulty)
            val updated = when (outcome) {
                CpuMatchOutcome.PLAYER_WIN -> target.copy(wins = target.wins + 1)
                CpuMatchOutcome.CPU_WIN -> target.copy(losses = target.losses + 1)
                CpuMatchOutcome.DRAW -> target.copy(draws = target.draws + 1)
            }
            when (difficulty) {
                CpuDifficulty.EASY -> current.copy(cpuEasy = updated)
                CpuDifficulty.NORMAL -> current.copy(cpuNormal = updated)
                CpuDifficulty.HARD -> current.copy(cpuHard = updated)
            }
        }
    }

    override suspend fun resetStats() {
        _statsFlow.value = MatchStats()
    }
}
