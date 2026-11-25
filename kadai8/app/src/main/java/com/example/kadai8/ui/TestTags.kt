package com.example.kadai8.ui

object TestTags {
    const val HOME_LOCAL_BUTTON = "home_local_button"
    const val HOME_CPU_BUTTON = "home_cpu_button"
    const val HOME_RULES_BUTTON = "home_rules_button"
    const val HOME_STATS_CARD = "home_stats_card"

    const val SETTINGS_SLIDER_N = "settings_slider_n"
    const val SETTINGS_SLIDER_M = "settings_slider_m"
    const val SETTINGS_DEC_N = "settings_dec_n"
    const val SETTINGS_INC_N = "settings_inc_n"
    const val SETTINGS_DEC_M = "settings_dec_m"
    const val SETTINGS_INC_M = "settings_inc_m"
    const val SETTINGS_EXACT_SWITCH = "settings_exact_switch"
    const val SETTINGS_START_BUTTON = "settings_start_button"

    const val GAME_STATUS_TEXT = "game_status_text"
    const val GAME_SUMMARY_TEXT = "game_summary_text"
    const val GAME_BOARD = "game_board"
    const val GAME_UNDO_BUTTON = "game_undo_button"
    const val GAME_RESTART_BUTTON = "game_restart_button"
    const val GAME_MENU_BUTTON = "game_menu_button"
    const val RESULT_DIALOG = "result_dialog"
    const val RESULT_TITLE_TEXT = "result_title_text"

    fun cell(row: Int, col: Int): String = "cell_${row}_${col}"
}
