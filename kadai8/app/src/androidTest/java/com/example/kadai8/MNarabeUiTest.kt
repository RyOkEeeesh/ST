package com.example.kadai8

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.kadai8.data.InMemoryGamePreferencesRepository
import com.example.kadai8.ui.TestTags
import com.example.kadai8.ui.navigation.MNarabeApp
import com.example.kadai8.ui.theme.Kadai8Theme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class MNarabeUiTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun localMatch_tapPlacesMarks_showsWinDialog_andUndoWorks() {
        val repository = InMemoryGamePreferencesRepository()
        composeTestRule.setContent {
            Kadai8Theme {
                MNarabeApp(
                    repository = repository,
                    minCpuDelayMs = 0L,
                )
            }
        }

        // ホーム画面 -> ローカル対戦 -> スタート (初期値 3×3・3目)
        composeTestRule.onNodeWithTag(TestTags.HOME_LOCAL_BUTTON).performClick()
        composeTestRule.onNodeWithTag(TestTags.SETTINGS_START_BUTTON).performClick()

        // (0,0) タップ -> TalkBack用 contentDescription が「1行1列、○」に変わる
        composeTestRule.onNodeWithTag(TestTags.cell(0, 0)).performClick()
        composeTestRule.onNodeWithContentDescription("1行1列、○").assertIsDisplayed()

        // 「ひとつ戻す」で「1行1列、空きマス」に戻る
        composeTestRule.onNodeWithTag(TestTags.GAME_UNDO_BUTTON).performClick()
        composeTestRule.onNodeWithContentDescription("1行1列、空きマス").assertIsDisplayed()

        // ○ が上段横3連で勝つまで進める
        composeTestRule.onNodeWithTag(TestTags.cell(0, 0)).performClick() // O
        composeTestRule.onNodeWithTag(TestTags.cell(1, 0)).performClick() // X
        composeTestRule.onNodeWithTag(TestTags.cell(0, 1)).performClick() // O
        composeTestRule.onNodeWithTag(TestTags.cell(1, 1)).performClick() // X
        composeTestRule.onNodeWithTag(TestTags.cell(0, 2)).performClick() // O wins

        // 結果ダイアログが表示され「○の勝ち」になる（仕様 5.6 / 11）
        composeTestRule.onNodeWithTag(TestTags.RESULT_DIALOG).assertIsDisplayed()
        composeTestRule.onNodeWithTag(TestTags.RESULT_TITLE_TEXT).assertTextContains("○の勝ち")

        // ダイアログを閉じた後も盤面が確認できること
        composeTestRule.onNodeWithText("閉じて盤面を確認する").performClick()
        composeTestRule.onNodeWithTag(TestTags.GAME_BOARD).assertIsDisplayed()
        composeTestRule.onNodeWithContentDescription("1行3列、○").assertIsDisplayed()
    }

    @Test
    fun settings_presetSelection_persistsAndRestoresAcrossNavigation() {
        val repository = InMemoryGamePreferencesRepository()
        composeTestRule.setContent {
            Kadai8Theme {
                MNarabeApp(
                    repository = repository,
                    minCpuDelayMs = 0L,
                )
            }
        }

        // ローカル設定画面でプリセット「15×15・5目 (五目並べ風)」を選択
        composeTestRule.onNodeWithTag(TestTags.HOME_LOCAL_BUTTON).performClick()
        composeTestRule.onNodeWithText("15×15・5目 (五目並べ風)").performClick()
        composeTestRule.onNodeWithText("15 × 15").assertIsDisplayed()
        composeTestRule.onNodeWithText("5個並び").assertIsDisplayed()

        // 一度ホームに戻り、CPU対戦設定を開いても前回の 15×15・5目 設定が復元される（仕様 5.3 / 11）
        composeTestRule.onNodeWithText("← 戻る").performClick()
        composeTestRule.onNodeWithTag(TestTags.HOME_CPU_BUTTON).performClick()
        composeTestRule.onNodeWithText("15 × 15").assertIsDisplayed()
        composeTestRule.onNodeWithText("5個並び").assertIsDisplayed()

        // ゲーム開始時にサマリ「15×15 / 5目」が表示されること
        composeTestRule.onNodeWithTag(TestTags.SETTINGS_START_BUTTON).performClick()
        composeTestRule.onNodeWithTag(TestTags.GAME_SUMMARY_TEXT).assertTextContains("15×15 / 5目")
    }
}
