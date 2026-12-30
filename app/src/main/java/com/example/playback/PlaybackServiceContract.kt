package com.example.playback

import android.os.Bundle
import androidx.media3.session.SessionCommand
import com.example.core.state.SleepTimerMode
import com.example.core.state.SleepTimerState

/**
 * Shared contract between ShurMediaService (MediaSession) and ShurViewModel (MediaController)
 * so sleep timer state lives inside the foreground playback service and stays in sync even
 * after the UI closes and reconnects.
 */
object PlaybackServiceContract {
    const val ACTION_START_SLEEP_TIMER_MINUTES = "com.example.shur.action.START_SLEEP_MINUTES"
    const val ACTION_START_SLEEP_TIMER_END_OF_SONG = "com.example.shur.action.START_SLEEP_END_OF_SONG"
    const val ACTION_CANCEL_SLEEP_TIMER = "com.example.shur.action.CANCEL_SLEEP_TIMER"
    const val ACTION_GET_SLEEP_TIMER = "com.example.shur.action.GET_SLEEP_TIMER"

    const val EXTRA_MINUTES = "extra_sleep_minutes"

    private const val KEY_MODE = "shur_sleep_mode"
    private const val KEY_TOTAL_SECONDS = "shur_sleep_total_seconds"
    private const val KEY_REMAINING_SECONDS = "shur_sleep_remaining_seconds"
    private const val KEY_IS_FADING = "shur_sleep_is_fading"
    private const val KEY_TARGET_MEDIA_ID = "shur_sleep_target_media_id"

    val CMD_START_MINUTES = SessionCommand(ACTION_START_SLEEP_TIMER_MINUTES, Bundle.EMPTY)
    val CMD_START_END_OF_SONG = SessionCommand(ACTION_START_SLEEP_TIMER_END_OF_SONG, Bundle.EMPTY)
    val CMD_CANCEL = SessionCommand(ACTION_CANCEL_SLEEP_TIMER, Bundle.EMPTY)
    val CMD_GET_STATE = SessionCommand(ACTION_GET_SLEEP_TIMER, Bundle.EMPTY)

    fun SleepTimerState.toBundle(): Bundle = Bundle().apply {
        putString(KEY_MODE, mode.name)
        putInt(KEY_TOTAL_SECONDS, totalSeconds)
        putInt(KEY_REMAINING_SECONDS, remainingSeconds)
        putBoolean(KEY_IS_FADING, isFading)
        if (targetMediaId != null) {
            putString(KEY_TARGET_MEDIA_ID, targetMediaId)
        }
    }

    fun fromBundle(extras: Bundle?): SleepTimerState {
        if (extras == null || !extras.containsKey(KEY_MODE)) return SleepTimerState()
        val mode = extras.getString(KEY_MODE)?.let { raw ->
            runCatching { SleepTimerMode.valueOf(raw) }.getOrNull()
        } ?: SleepTimerMode.OFF
        return SleepTimerState(
            mode = mode,
            totalSeconds = extras.getInt(KEY_TOTAL_SECONDS, 0).coerceAtLeast(0),
            remainingSeconds = extras.getInt(KEY_REMAINING_SECONDS, 0).coerceAtLeast(0),
            isFading = extras.getBoolean(KEY_IS_FADING, false),
            targetMediaId = extras.getString(KEY_TARGET_MEDIA_ID)
        )
    }
}
