package com.example.core.state

import java.util.Locale
import kotlin.math.ceil
import kotlin.math.roundToInt
import kotlin.math.roundToLong

enum class SleepTimerMode {
    OFF,
    DURATION,
    END_OF_SONG
}

data class SleepTimerState(
    val mode: SleepTimerMode = SleepTimerMode.OFF,
    val totalSeconds: Int = 0,
    val remainingSeconds: Int = 0,
    val isFading: Boolean = false,
    val targetMediaId: String? = null
) {
    val isActive: Boolean
        get() = mode != SleepTimerMode.OFF

    fun formatRemaining(zeroPadMinutes: Boolean = false): String {
        if (mode == SleepTimerMode.OFF) return ""
        if (mode == SleepTimerMode.END_OF_SONG && remainingSeconds <= 0) {
            return "End of song"
        }
        val safeSec = remainingSeconds.coerceAtLeast(0)
        val hours = safeSec / 3600
        val mins = (safeSec % 3600) / 60
        val secs = safeSec % 60
        return if (hours > 0) {
            String.format(Locale.US, "%d:%02d:%02d", hours, mins, secs)
        } else {
            TimeFormatter.formatDuration(safeSec, zeroPadMinutes = zeroPadMinutes)
        }
    }
}

/**
 * Pure Kotlin helpers for playback speed clamping/formatting and sleep timer fade-out math.
 */
object SleepTimerEngine {
    const val MIN_SPEED = 0.5f
    const val MAX_SPEED = 2.0f
    const val DEFAULT_SPEED = 1.0f

    const val MIN_CUSTOM_MINUTES = 1
    const val MAX_CUSTOM_MINUTES = 480

    const val DURATION_FADE_MS = 10_000L
    const val END_OF_SONG_FADE_MS = 8_000L

    val SPEED_PRESETS: List<Float> = listOf(0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 2.0f)
    val SLEEP_PRESET_MINUTES: List<Int> = listOf(15, 30, 45, 60)

    fun clampSpeed(speed: Float): Float {
        if (!speed.isFinite()) return DEFAULT_SPEED
        val clamped = speed.coerceIn(MIN_SPEED, MAX_SPEED)
        return (clamped * 100f).roundToInt() / 100f
    }

    fun formatSpeed(speed: Float): String {
        val safe = clampSpeed(speed)
        val hundredths = (safe * 100f).roundToInt()
        return if (hundredths % 10 == 0) {
            String.format(Locale.US, "%.1fx", safe)
        } else {
            String.format(Locale.US, "%.2fx", safe)
        }
    }

    fun clampSleepMinutes(minutes: Int): Int =
        minutes.coerceIn(MIN_CUSTOM_MINUTES, MAX_CUSTOM_MINUTES)

    /**
     * Computes effective fade-out duration so short custom timers (e.g., 1 min) or short songs
     * still play normally before ramping down cleanly to zero.
     */
    fun effectiveFadeDurationMs(totalDurationMs: Long, maxFadeMs: Long): Long {
        if (totalDurationMs <= 0L) return maxFadeMs
        return minOf(maxFadeMs, (totalDurationMs / 2L).coerceAtLeast(1_500L))
    }

    /**
     * Smooth exponential-feel fade curve (linear^2) from 1.0 down to 0.0 during the fade window.
     */
    fun computeFadeVolume(
        remainingMs: Long,
        totalDurationMs: Long,
        maxFadeMs: Long = DURATION_FADE_MS
    ): Float {
        val fadeMs = effectiveFadeDurationMs(totalDurationMs, maxFadeMs).coerceAtLeast(1L)
        if (remainingMs >= fadeMs) return 1f
        if (remainingMs <= 0L) return 0f
        val linear = (remainingMs.toFloat() / fadeMs.toFloat()).coerceIn(0f, 1f)
        return linear * linear
    }

    /**
     * Computes real-world milliseconds remaining in the current track accounting for playback speed.
     * Returns -1L when track duration is unknown.
     */
    fun computeEndOfSongRemainingMs(
        positionMs: Long,
        durationMs: Long,
        speed: Float
    ): Long {
        if (durationMs <= 0L) return -1L
        val safeSpeed = clampSpeed(speed)
        val mediaRemaining = (durationMs - positionMs.coerceAtLeast(0L)).coerceAtLeast(0L)
        return (mediaRemaining.toDouble() / safeSpeed.toDouble()).roundToLong()
    }

    fun remainingSecondsFromMs(remainingMs: Long): Int {
        if (remainingMs <= 0L) return 0
        return ceil(remainingMs / 1000.0).toInt().coerceAtLeast(1)
    }
}
