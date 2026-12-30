package com.example.ui.components

import android.os.SystemClock
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState

private class TapCooldownState {
    var lastInvokeElapsedMs: Long = 0L
}

/**
 * Remembers a tap callback that ignores rapid repeated taps within [cooldownMs].
 */
@Composable
fun rememberThrottledAction(
    cooldownMs: Long = 350L,
    onAction: () -> Unit
): () -> Unit {
    val latestAction by rememberUpdatedState(onAction)
    val state = remember { TapCooldownState() }
    return remember(cooldownMs) {
        {
            val now = SystemClock.elapsedRealtime()
            if (now - state.lastInvokeElapsedMs >= cooldownMs) {
                state.lastInvokeElapsedMs = now
                latestAction()
            }
        }
    }
}

/**
 * Remembers a parameterized tap callback that ignores rapid repeated taps within [cooldownMs].
 */
@Composable
fun <T> rememberThrottledAction(
    cooldownMs: Long = 350L,
    onAction: (T) -> Unit
): (T) -> Unit {
    val latestAction by rememberUpdatedState(onAction)
    val state = remember { TapCooldownState() }
    return remember(cooldownMs) {
        { arg: T ->
            val now = SystemClock.elapsedRealtime()
            if (now - state.lastInvokeElapsedMs >= cooldownMs) {
                state.lastInvokeElapsedMs = now
                latestAction(arg)
            }
        }
    }
}
