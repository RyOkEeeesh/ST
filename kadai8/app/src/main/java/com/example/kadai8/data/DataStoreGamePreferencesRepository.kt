package com.example.kadai8.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.kadai8.domain.model.CpuDifficulty
import com.example.kadai8.domain.model.FirstTurnOption
import com.example.kadai8.domain.model.GameConfig
import com.example.kadai8.domain.model.GameSettings
import com.example.kadai8.domain.model.LocalRecordCount
import com.example.kadai8.domain.model.Mark
import com.example.kadai8.domain.model.MatchStats
import com.example.kadai8.domain.model.RecordCount
import com.example.kadai8.domain.repository.CpuMatchOutcome
import com.example.kadai8.domain.repository.GamePreferencesRepository
import java.io.IOException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map

private val Context.gameDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "m_narabe_preferences",
)

class DataStoreGamePreferencesRepository(
    private val dataStore: DataStore<Preferences>,
) : GamePreferencesRepository {

    constructor(context: Context) : this(context.applicationContext.gameDataStore)

    override val settingsFlow: Flow<GameSettings> = dataStore.data
        .catch { exception ->
            if (exception is IOException) {
                emit(emptyPreferences())
            } else {
                throw exception
            }
        }
        .map { prefs ->
            val n = prefs[Keys.BOARD_SIZE_N] ?: GameConfig.DEFAULT_BOARD_SIZE
            val m = prefs[Keys.WIN_LENGTH_M] ?: GameConfig.DEFAULT_WIN_LENGTH
            val firstTurn = prefs[Keys.FIRST_TURN_OPTION]
                ?.let { runCatching { FirstTurnOption.valueOf(it) }.getOrNull() }
                ?: FirstTurnOption.O
            val exactMatch = prefs[Keys.EXACT_MATCH_ONLY] ?: false
            val playerMark = prefs[Keys.PLAYER_MARK]
                ?.let { runCatching { Mark.valueOf(it) }.getOrNull() }
                ?: Mark.O
            val difficulty = prefs[Keys.CPU_DIFFICULTY]
                ?.let { runCatching { CpuDifficulty.valueOf(it) }.getOrNull() }
                ?: CpuDifficulty.NORMAL
            val soundEnabled = prefs[Keys.SOUND_ENABLED] ?: true
            val hapticsEnabled = prefs[Keys.HAPTICS_ENABLED] ?: true

            GameSettings(
                n = n,
                m = m,
                firstTurnOption = firstTurn,
                exactMatchOnly = exactMatch,
                playerMark = playerMark,
                cpuDifficulty = difficulty,
                soundEnabled = soundEnabled,
                hapticsEnabled = hapticsEnabled,
            ).normalized()
        }

    override val statsFlow: Flow<MatchStats> = dataStore.data
        .catch { exception ->
            if (exception is IOException) {
                emit(emptyPreferences())
            } else {
                throw exception
            }
        }
        .map { prefs ->
            MatchStats(
                local = LocalRecordCount(
                    oWins = prefs[Keys.LOCAL_O_WINS] ?: 0,
                    xWins = prefs[Keys.LOCAL_X_WINS] ?: 0,
                    draws = prefs[Keys.LOCAL_DRAWS] ?: 0,
                ),
                cpuEasy = RecordCount(
                    wins = prefs[Keys.CPU_EASY_WINS] ?: 0,
                    losses = prefs[Keys.CPU_EASY_LOSSES] ?: 0,
                    draws = prefs[Keys.CPU_EASY_DRAWS] ?: 0,
                ),
                cpuNormal = RecordCount(
                    wins = prefs[Keys.CPU_NORMAL_WINS] ?: 0,
                    losses = prefs[Keys.CPU_NORMAL_LOSSES] ?: 0,
                    draws = prefs[Keys.CPU_NORMAL_DRAWS] ?: 0,
                ),
                cpuHard = RecordCount(
                    wins = prefs[Keys.CPU_HARD_WINS] ?: 0,
                    losses = prefs[Keys.CPU_HARD_LOSSES] ?: 0,
                    draws = prefs[Keys.CPU_HARD_DRAWS] ?: 0,
                ),
            )
        }

    override suspend fun updateSettings(settings: GameSettings) {
        val normalized = settings.normalized()
        dataStore.edit { prefs ->
            prefs[Keys.BOARD_SIZE_N] = normalized.n
            prefs[Keys.WIN_LENGTH_M] = normalized.m
            prefs[Keys.FIRST_TURN_OPTION] = normalized.firstTurnOption.name
            prefs[Keys.EXACT_MATCH_ONLY] = normalized.exactMatchOnly
            prefs[Keys.PLAYER_MARK] = normalized.playerMark.name
            prefs[Keys.CPU_DIFFICULTY] = normalized.cpuDifficulty.name
            prefs[Keys.SOUND_ENABLED] = normalized.soundEnabled
            prefs[Keys.HAPTICS_ENABLED] = normalized.hapticsEnabled
        }
    }

    override suspend fun recordLocalResult(winner: Mark?) {
        dataStore.edit { prefs ->
            when (winner) {
                Mark.O -> prefs[Keys.LOCAL_O_WINS] = (prefs[Keys.LOCAL_O_WINS] ?: 0) + 1
                Mark.X -> prefs[Keys.LOCAL_X_WINS] = (prefs[Keys.LOCAL_X_WINS] ?: 0) + 1
                null -> prefs[Keys.LOCAL_DRAWS] = (prefs[Keys.LOCAL_DRAWS] ?: 0) + 1
            }
        }
    }

    override suspend fun recordCpuResult(difficulty: CpuDifficulty, outcome: CpuMatchOutcome) {
        dataStore.edit { prefs ->
            val key = when (difficulty) {
                CpuDifficulty.EASY -> when (outcome) {
                    CpuMatchOutcome.PLAYER_WIN -> Keys.CPU_EASY_WINS
                    CpuMatchOutcome.CPU_WIN -> Keys.CPU_EASY_LOSSES
                    CpuMatchOutcome.DRAW -> Keys.CPU_EASY_DRAWS
                }
                CpuDifficulty.NORMAL -> when (outcome) {
                    CpuMatchOutcome.PLAYER_WIN -> Keys.CPU_NORMAL_WINS
                    CpuMatchOutcome.CPU_WIN -> Keys.CPU_NORMAL_LOSSES
                    CpuMatchOutcome.DRAW -> Keys.CPU_NORMAL_DRAWS
                }
                CpuDifficulty.HARD -> when (outcome) {
                    CpuMatchOutcome.PLAYER_WIN -> Keys.CPU_HARD_WINS
                    CpuMatchOutcome.CPU_WIN -> Keys.CPU_HARD_LOSSES
                    CpuMatchOutcome.DRAW -> Keys.CPU_HARD_DRAWS
                }
            }
            prefs[key] = (prefs[key] ?: 0) + 1
        }
    }

    override suspend fun resetStats() {
        dataStore.edit { prefs ->
            prefs.remove(Keys.LOCAL_O_WINS)
            prefs.remove(Keys.LOCAL_X_WINS)
            prefs.remove(Keys.LOCAL_DRAWS)
            prefs.remove(Keys.CPU_EASY_WINS)
            prefs.remove(Keys.CPU_EASY_LOSSES)
            prefs.remove(Keys.CPU_EASY_DRAWS)
            prefs.remove(Keys.CPU_NORMAL_WINS)
            prefs.remove(Keys.CPU_NORMAL_LOSSES)
            prefs.remove(Keys.CPU_NORMAL_DRAWS)
            prefs.remove(Keys.CPU_HARD_WINS)
            prefs.remove(Keys.CPU_HARD_LOSSES)
            prefs.remove(Keys.CPU_HARD_DRAWS)
        }
    }

    private object Keys {
        val BOARD_SIZE_N = intPreferencesKey("board_size_n")
        val WIN_LENGTH_M = intPreferencesKey("win_length_m")
        val FIRST_TURN_OPTION = stringPreferencesKey("first_turn_option")
        val EXACT_MATCH_ONLY = booleanPreferencesKey("exact_match_only")
        val PLAYER_MARK = stringPreferencesKey("player_mark")
        val CPU_DIFFICULTY = stringPreferencesKey("cpu_difficulty")
        val SOUND_ENABLED = booleanPreferencesKey("sound_enabled")
        val HAPTICS_ENABLED = booleanPreferencesKey("haptics_enabled")

        val LOCAL_O_WINS = intPreferencesKey("local_o_wins")
        val LOCAL_X_WINS = intPreferencesKey("local_x_wins")
        val LOCAL_DRAWS = intPreferencesKey("local_draws")

        val CPU_EASY_WINS = intPreferencesKey("cpu_easy_wins")
        val CPU_EASY_LOSSES = intPreferencesKey("cpu_easy_losses")
        val CPU_EASY_DRAWS = intPreferencesKey("cpu_easy_draws")

        val CPU_NORMAL_WINS = intPreferencesKey("cpu_normal_wins")
        val CPU_NORMAL_LOSSES = intPreferencesKey("cpu_normal_losses")
        val CPU_NORMAL_DRAWS = intPreferencesKey("cpu_normal_draws")

        val CPU_HARD_WINS = intPreferencesKey("cpu_hard_wins")
        val CPU_HARD_LOSSES = intPreferencesKey("cpu_hard_losses")
        val CPU_HARD_DRAWS = intPreferencesKey("cpu_hard_draws")
    }
}

object GameRepositoryProvider {
    @Volatile
    private var defaultInstance: GamePreferencesRepository? = null

    @Volatile
    var overrideForTesting: GamePreferencesRepository? = null

    fun get(context: Context): GamePreferencesRepository {
        overrideForTesting?.let { return it }
        return defaultInstance ?: synchronized(this) {
            overrideForTesting
                ?: defaultInstance
                ?: DataStoreGamePreferencesRepository(context.applicationContext).also {
                    defaultInstance = it
                }
        }
    }
}
