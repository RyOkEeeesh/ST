package com.example.kadai8.ui.feedback

import android.media.AudioManager
import android.media.ToneGenerator
import android.view.HapticFeedbackConstants
import android.view.View
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalView

enum class FeedbackEvent {
    MOVE_PLACED,
    GAME_WON,
    GAME_DRAW,
    UNDO,
}

class GameFeedbackController(
    private val view: View,
) {
    private var toneGenerator: ToneGenerator? = runCatching {
        ToneGenerator(AudioManager.STREAM_MUSIC, 45)
    }.getOrNull()

    fun trigger(
        event: FeedbackEvent,
        soundEnabled: Boolean,
        hapticsEnabled: Boolean,
    ) {
        if (hapticsEnabled) {
            runCatching {
                val constant = when (event) {
                    FeedbackEvent.MOVE_PLACED -> HapticFeedbackConstants.KEYBOARD_TAP
                    FeedbackEvent.GAME_WON -> HapticFeedbackConstants.LONG_PRESS
                    FeedbackEvent.GAME_DRAW -> HapticFeedbackConstants.CLOCK_TICK
                    FeedbackEvent.UNDO -> HapticFeedbackConstants.CLOCK_TICK
                }
                view.performHapticFeedback(constant)
            }
        }

        if (soundEnabled) {
            runCatching {
                val generator = toneGenerator ?: return@runCatching
                when (event) {
                    FeedbackEvent.MOVE_PLACED ->
                        generator.startTone(ToneGenerator.TONE_PROP_BEEP, 35)
                    FeedbackEvent.GAME_WON ->
                        generator.startTone(ToneGenerator.TONE_PROP_ACK, 160)
                    FeedbackEvent.GAME_DRAW ->
                        generator.startTone(ToneGenerator.TONE_PROP_BEEP2, 110)
                    FeedbackEvent.UNDO ->
                        generator.startTone(ToneGenerator.TONE_PROP_NACK, 45)
                }
            }
        }
    }

    fun release() {
        runCatching {
            toneGenerator?.release()
        }
        toneGenerator = null
    }
}

@Composable
fun rememberGameFeedbackController(): GameFeedbackController {
    val view = LocalView.current
    val controller = remember(view) { GameFeedbackController(view) }
    DisposableEffect(controller) {
        onDispose {
            controller.release()
        }
    }
    return controller
}
