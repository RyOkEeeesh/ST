package com.example.kadai8.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.kadai8.R
import com.example.kadai8.domain.model.CpuDifficulty
import com.example.kadai8.domain.model.FirstTurnOption
import com.example.kadai8.domain.model.GameConfig
import com.example.kadai8.domain.model.GameMode
import com.example.kadai8.domain.model.GamePreset
import com.example.kadai8.domain.model.GameSettings
import com.example.kadai8.domain.model.Mark
import com.example.kadai8.ui.TestTags
import com.example.kadai8.ui.components.MarkCanvasIcon
import kotlin.math.roundToInt
import kotlinx.coroutines.launch

@Composable
fun SettingsRoute(
    viewModel: SettingsViewModel,
    onBack: () -> Unit,
    onStartGame: (GameMode, GameSettings) -> Unit,
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()

    SettingsScreen(
        uiState = uiState,
        onEvent = viewModel::onEvent,
        onBack = onBack,
        onStartClick = {
            scope.launch {
                viewModel.persistNow()
                onStartGame(uiState.gameMode, uiState.settings)
            }
        },
    )
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    uiState: SettingsUiState,
    onEvent: (SettingsUiEvent) -> Unit,
    onBack: () -> Unit,
    onStartClick: () -> Unit,
) {
    val settings = uiState.settings
    val titleRes = if (uiState.gameMode == GameMode.CPU) {
        R.string.settings_title_cpu
    } else {
        R.string.settings_title_local
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(titleRes)) },
                navigationIcon = {
                    TextButton(onClick = onBack) {
                        Text("← " + stringResource(R.string.common_back))
                    }
                },
            )
        },
        bottomBar = {
            Surface(
                tonalElevation = 3.dp,
                shadowElevation = 6.dp,
            ) {
                Button(
                    onClick = onStartClick,
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 20.dp, vertical = 12.dp)
                        .height(56.dp)
                        .testTag(TestTags.SETTINGS_START_BUTTON),
                    shape = RoundedCornerShape(16.dp),
                ) {
                    Text(
                        text = stringResource(R.string.settings_start_game),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // 1. プリセット選択チップ（仕様 3.3 / 5.3）
            SettingsCard(title = stringResource(R.string.settings_section_presets)) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    val presetItems = listOf(
                        GamePreset.STANDARD_3X3 to stringResource(R.string.preset_standard_3x3),
                        GamePreset.FIVE_BY_FOUR to stringResource(R.string.preset_5x4),
                        GamePreset.GOMOKU_15X5 to stringResource(R.string.preset_gomoku_15x5),
                    )
                    for ((preset, label) in presetItems) {
                        FilterChip(
                            selected = uiState.activePreset == preset,
                            onClick = { onEvent(SettingsUiEvent.SelectPreset(preset)) },
                            label = { Text(label) },
                        )
                    }
                }
            }

            // 2. 盤面サイズ n と 勝利個数 m のスライダー（仕様 3.2 / 3.4 / 5.3）
            SettingsCard {
                // 盤面サイズ n (3〜15)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(R.string.settings_board_size_label),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        val decNDesc = stringResource(R.string.settings_decrease_n_cd)
                        OutlinedButton(
                            onClick = { onEvent(SettingsUiEvent.ChangeBoardSize(settings.n - 1)) },
                            enabled = settings.n > GameConfig.MIN_BOARD_SIZE,
                            contentPadding = PaddingValues(0.dp),
                            modifier = Modifier
                                .size(34.dp)
                                .testTag(TestTags.SETTINGS_DEC_N)
                                .semantics { contentDescription = decNDesc },
                        ) {
                            Text("－")
                        }
                        Text(
                            text = stringResource(R.string.settings_board_size_value, settings.n),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary,
                        )
                        val incNDesc = stringResource(R.string.settings_increase_n_cd)
                        OutlinedButton(
                            onClick = { onEvent(SettingsUiEvent.ChangeBoardSize(settings.n + 1)) },
                            enabled = settings.n < GameConfig.MAX_BOARD_SIZE,
                            contentPadding = PaddingValues(0.dp),
                            modifier = Modifier
                                .size(34.dp)
                                .testTag(TestTags.SETTINGS_INC_N)
                                .semantics { contentDescription = incNDesc },
                        ) {
                            Text("＋")
                        }
                    }
                }

                Slider(
                    value = settings.n.toFloat(),
                    onValueChange = { value ->
                        onEvent(SettingsUiEvent.ChangeBoardSize(value.roundToInt()))
                    },
                    valueRange = GameConfig.MIN_BOARD_SIZE.toFloat()..GameConfig.MAX_BOARD_SIZE.toFloat(),
                    steps = GameConfig.MAX_BOARD_SIZE - GameConfig.MIN_BOARD_SIZE - 1,
                    modifier = Modifier.testTag(TestTags.SETTINGS_SLIDER_N),
                )

                HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))

                // 勝利個数 m (3〜n)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(R.string.settings_win_length_label),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                    )
                    if (settings.n <= GameConfig.MIN_WIN_LENGTH) {
                        Text(
                            text = stringResource(R.string.settings_win_length_fixed),
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    } else {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            val decMDesc = stringResource(R.string.settings_decrease_m_cd)
                            OutlinedButton(
                                onClick = { onEvent(SettingsUiEvent.ChangeWinLength(settings.m - 1)) },
                                enabled = settings.m > GameConfig.MIN_WIN_LENGTH,
                                contentPadding = PaddingValues(0.dp),
                                modifier = Modifier
                                    .size(34.dp)
                                    .testTag(TestTags.SETTINGS_DEC_M)
                                    .semantics { contentDescription = decMDesc },
                            ) {
                                Text("－")
                            }
                            Text(
                                text = stringResource(R.string.settings_win_length_value, settings.m),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary,
                            )
                            val incMDesc = stringResource(R.string.settings_increase_m_cd)
                            OutlinedButton(
                                onClick = { onEvent(SettingsUiEvent.ChangeWinLength(settings.m + 1)) },
                                enabled = settings.m < settings.n,
                                contentPadding = PaddingValues(0.dp),
                                modifier = Modifier
                                    .size(34.dp)
                                    .testTag(TestTags.SETTINGS_INC_M)
                                    .semantics { contentDescription = incMDesc },
                            ) {
                                Text("＋")
                            }
                        }
                    }
                }

                val maxSliderM = maxOf(GameConfig.MIN_WIN_LENGTH + 1, settings.n)
                val sliderStepsM = (maxSliderM - GameConfig.MIN_WIN_LENGTH - 1).coerceAtLeast(0)
                Slider(
                    value = settings.m.toFloat(),
                    onValueChange = { value ->
                        onEvent(SettingsUiEvent.ChangeWinLength(value.roundToInt()))
                    },
                    valueRange = GameConfig.MIN_WIN_LENGTH.toFloat()..maxSliderM.toFloat(),
                    steps = sliderStepsM,
                    enabled = settings.n > GameConfig.MIN_WIN_LENGTH,
                    modifier = Modifier.testTag(TestTags.SETTINGS_SLIDER_M),
                )
            }

            // 3. 先手選択＆長連ルールスイッチ
            SettingsCard {
                Text(
                    text = stringResource(R.string.settings_first_turn_label),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                )
                Spacer(modifier = Modifier.height(8.dp))

                val turnOptions = listOf(
                    FirstTurnOption.O to stringResource(R.string.first_turn_o),
                    FirstTurnOption.X to stringResource(R.string.first_turn_x),
                    FirstTurnOption.RANDOM to stringResource(R.string.first_turn_random),
                )
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    turnOptions.forEachIndexed { index, (option, label) ->
                        SegmentedButton(
                            selected = settings.firstTurnOption == option,
                            onClick = { onEvent(SettingsUiEvent.ChangeFirstTurn(option)) },
                            shape = SegmentedButtonDefaults.itemShape(
                                index = index,
                                count = turnOptions.size,
                            ),
                            label = { Text(label) },
                        )
                    }
                }

                HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                        Text(
                            text = stringResource(R.string.settings_overline_title),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        val overlineDesc = if (settings.exactMatchOnly) {
                            stringResource(
                                R.string.settings_overline_on_desc,
                                settings.m,
                                settings.m + 1,
                            )
                        } else {
                            stringResource(R.string.settings_overline_off_desc, settings.m)
                        }
                        Text(
                            text = overlineDesc,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Switch(
                        checked = settings.exactMatchOnly,
                        onCheckedChange = { onEvent(SettingsUiEvent.ChangeExactMatchOnly(it)) },
                        modifier = Modifier.testTag(TestTags.SETTINGS_EXACT_SWITCH),
                    )
                }
            }

            // 4. CPU対戦専用設定（自分の記号・先手後手プレビュー・CPU強さ）
            if (uiState.gameMode == GameMode.CPU) {
                SettingsCard(title = stringResource(R.string.settings_cpu_section)) {
                    Text(
                        text = stringResource(R.string.settings_player_mark_label),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Spacer(modifier = Modifier.height(8.dp))

                    val markOptions = listOf(Mark.O, Mark.X)
                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        markOptions.forEachIndexed { index, mark ->
                            SegmentedButton(
                                selected = settings.playerMark == mark,
                                onClick = { onEvent(SettingsUiEvent.ChangePlayerMark(mark)) },
                                shape = SegmentedButtonDefaults.itemShape(
                                    index = index,
                                    count = markOptions.size,
                                ),
                                icon = { MarkCanvasIcon(mark = mark, size = 16.dp) },
                                label = { Text(mark.symbol) },
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))
                    val turnPreviewText = when (settings.firstTurnOption) {
                        FirstTurnOption.RANDOM -> stringResource(
                            R.string.settings_turn_order_random,
                            settings.playerMark.symbol,
                        )
                        FirstTurnOption.O -> if (settings.playerMark == Mark.O) {
                            stringResource(
                                R.string.settings_turn_order_you_first,
                                Mark.O.symbol,
                                Mark.X.symbol,
                            )
                        } else {
                            stringResource(
                                R.string.settings_turn_order_cpu_first,
                                Mark.X.symbol,
                                Mark.O.symbol,
                            )
                        }
                        FirstTurnOption.X -> if (settings.playerMark == Mark.X) {
                            stringResource(
                                R.string.settings_turn_order_you_first,
                                Mark.X.symbol,
                                Mark.O.symbol,
                            )
                        } else {
                            stringResource(
                                R.string.settings_turn_order_cpu_first,
                                Mark.O.symbol,
                                Mark.X.symbol,
                            )
                        }
                    }
                    Text(
                        text = turnPreviewText,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary,
                    )

                    HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp))

                    Text(
                        text = stringResource(R.string.settings_cpu_difficulty_label),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Spacer(modifier = Modifier.height(8.dp))

                    val difficulties = listOf(
                        CpuDifficulty.EASY to stringResource(R.string.difficulty_easy),
                        CpuDifficulty.NORMAL to stringResource(R.string.difficulty_normal),
                        CpuDifficulty.HARD to stringResource(R.string.difficulty_hard),
                    )
                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        difficulties.forEachIndexed { index, (diff, label) ->
                            SegmentedButton(
                                selected = settings.cpuDifficulty == diff,
                                onClick = { onEvent(SettingsUiEvent.ChangeCpuDifficulty(diff)) },
                                shape = SegmentedButtonDefaults.itemShape(
                                    index = index,
                                    count = difficulties.size,
                                ),
                                label = { Text(label) },
                            )
                        }
                    }
                }
            }

            // 5. サウンド・振動設定
            SettingsCard(title = stringResource(R.string.settings_feedback_section)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(R.string.settings_sound_label),
                        style = MaterialTheme.typography.bodyLarge,
                    )
                    Switch(
                        checked = settings.soundEnabled,
                        onCheckedChange = { onEvent(SettingsUiEvent.ChangeSoundEnabled(it)) },
                    )
                }
                Spacer(modifier = Modifier.height(4.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(R.string.settings_haptics_label),
                        style = MaterialTheme.typography.bodyLarge,
                    )
                    Switch(
                        checked = settings.hapticsEnabled,
                        onCheckedChange = { onEvent(SettingsUiEvent.ChangeHapticsEnabled(it)) },
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))
        }
    }
}

@Composable
private fun SettingsCard(
    title: String? = null,
    content: @Composable () -> Unit,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        ),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
        ) {
            if (title != null) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold,
                )
                Spacer(modifier = Modifier.height(10.dp))
            }
            content()
        }
    }
}
