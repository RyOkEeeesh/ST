package com.example.kadai8.domain.cpu

import com.example.kadai8.domain.model.CpuDifficulty
import com.example.kadai8.domain.model.GameState
import com.example.kadai8.domain.model.Move
import kotlin.random.Random

interface CpuPlayer {
    suspend fun chooseMove(state: GameState): Move
}

object CpuPlayerFactory {
    fun create(
        difficulty: CpuDifficulty,
        random: Random = Random.Default,
    ): CpuPlayer = when (difficulty) {
        CpuDifficulty.EASY -> EasyCpuPlayer(random = random)
        CpuDifficulty.NORMAL -> NormalCpuPlayer()
        CpuDifficulty.HARD -> HardCpuPlayer()
    }
}
