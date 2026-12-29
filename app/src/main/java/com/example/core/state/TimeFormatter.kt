package com.example.core.state

/**
 * Pure Kotlin duration formatting utility.
 */
object TimeFormatter {
    fun formatDuration(totalSeconds: Int, zeroPadMinutes: Boolean = false): String {
        val safe = totalSeconds.coerceAtLeast(0)
        val minutes = safe / 60
        val seconds = safe % 60
        val minText = if (zeroPadMinutes && minutes < 10) "0$minutes" else "$minutes"
        val secText = if (seconds < 10) "0$seconds" else "$seconds"
        return "$minText:$secText"
    }
}
