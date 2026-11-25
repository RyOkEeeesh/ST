package com.example.kadai8.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

val IndigoPrimaryLight = Color(0xFF2B4C7E)
val IndigoSecondaryLight = Color(0xFF4F5D75)
val CoralTertiaryLight = Color(0xFFC85A32)

val IndigoPrimaryDark = Color(0xFFA8C7FA)
val IndigoSecondaryDark = Color(0xFFBFC6DC)
val CoralTertiaryDark = Color(0xFFFFB59D)

@Immutable
data class GameBoardColors(
    val markO: Color,
    val markX: Color,
    val boardSurface: Color,
    val boardBorder: Color,
    val gridLine: Color,
    val lastMoveFill: Color,
    val lastMoveBorder: Color,
    val winningCellFill: Color,
    val winningLine: Color,
)

val LightGameBoardColors = GameBoardColors(
    markO = Color(0xFFD84315),         // 鮮やかなバーミリオンレッド
    markX = Color(0xFF0277BD),         // 視認性の高いオーシャンブルー
    boardSurface = Color(0xFFFDFBF7),  // 温かみのある盤面アイボリー
    boardBorder = Color(0xFF475569),
    gridLine = Color(0xFF94A3B8),
    lastMoveFill = Color(0x263B82F6),
    lastMoveBorder = Color(0xFF2563EB),
    winningCellFill = Color(0x4DF59E0B),
    winningLine = Color(0xFFD97706),
)

val DarkGameBoardColors = GameBoardColors(
    markO = Color(0xFFFF8A65),         // ダーク背景で映えるコーラルオレンジ
    markX = Color(0xFF4FC3F7),         // ダーク背景で映えるスカイブルー
    boardSurface = Color(0xFF1E2430),  // 落ち着いたダークスレート盤面
    boardBorder = Color(0xFF94A3B8),
    gridLine = Color(0xFF475569),
    lastMoveFill = Color(0x3360A5FA),
    lastMoveBorder = Color(0xFF60A5FA),
    winningCellFill = Color(0x40FBBF24),
    winningLine = Color(0xFFFBBF24),
)

val LocalGameBoardColors = staticCompositionLocalOf { LightGameBoardColors }
