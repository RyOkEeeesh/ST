package com.example.kadai8.domain.repository

import com.example.kadai8.domain.model.CpuDifficulty
import com.example.kadai8.domain.model.GameSettings
import com.example.kadai8.domain.model.Mark
import com.example.kadai8.domain.model.MatchStats
import kotlinx.coroutines.flow.Flow

enum class CpuMatchOutcome {
    PLAYER_WIN,
    CPU_WIN,
    DRAW,
}

interface GamePreferencesRepository {
    val settingsFlow: Flow<GameSettings>
    val statsFlow: Flow<MatchStats>

    suspend fun updateSettings(settings: GameSettings)
    suspend fun recordLocalResult(winner: Mark?)
    suspend fun recordCpuResult(difficulty: CpuDifficulty, outcome: CpuMatchOutcome)
    suspend fun resetStats()
}
