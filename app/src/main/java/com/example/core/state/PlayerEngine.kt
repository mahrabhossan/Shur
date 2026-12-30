package com.example.core.state

import com.example.core.model.Track
import kotlin.random.Random

enum class RepeatMode {
    OFF,
    ALL,
    ONE
}

enum class LibraryLoadState {
    CHECKING_PERMISSION,
    PERMISSION_REQUIRED,
    PERMISSION_DENIED,
    LOADING,
    LOADED
}

data class PlaybackProgressState(
    val positionSeconds: Int = 0,
    val durationSeconds: Int = 0
) {
    fun progressFraction(fallbackDurationSeconds: Int): Float {
        val dur = (if (durationSeconds > 0) durationSeconds else fallbackDurationSeconds).coerceAtLeast(1)
        return (positionSeconds.toFloat() / dur.toFloat()).coerceIn(0f, 1f)
    }
}

data class MiniPlayerState(
    val currentTrack: Track? = null,
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = false
)

data class PlaybackState(
    val loadState: LibraryLoadState = LibraryLoadState.CHECKING_PERMISSION,
    val library: List<Track> = emptyList(),
    val currentTrackId: String? = null,
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = false,
    val isLoadingSimilar: Boolean = false,
    val positionSeconds: Int = 0,
    val durationSeconds: Int = 0,
    val shuffleEnabled: Boolean = false,
    val repeatMode: RepeatMode = RepeatMode.OFF,
    val calmQueueIds: List<String> = emptyList(),
    val queueIds: List<String> = emptyList(),
    val onlineTracksById: Map<String, Track> = emptyMap(),
    val recoveredTracksById: Map<String, Track> = emptyMap(),
    val playbackSpeed: Float = SleepTimerEngine.DEFAULT_SPEED,
    val sleepTimer: SleepTimerState = SleepTimerState()
) {
    val currentTrack: Track?
        get() = currentTrackId?.let { id ->
            library.firstOrNull { it.id == id }
                ?: onlineTracksById[id]
                ?: recoveredTracksById[id]
        }

    val activeDurationSeconds: Int
        get() = if (durationSeconds > 0) durationSeconds else currentTrack?.durationSeconds ?: 0

    val calmQueueTracks: List<Track>
        get() = calmQueueIds.mapNotNull { id ->
            library.firstOrNull { it.id == id }
                ?: onlineTracksById[id]
                ?: recoveredTracksById[id]
        }

    val calmQueueTotalSeconds: Int
        get() = calmQueueTracks.sumOf { it.durationSeconds }

    val progressFraction: Float
        get() {
            val dur = activeDurationSeconds.coerceAtLeast(1)
            return if (currentTrack == null) 0f
            else (positionSeconds.toFloat() / dur.toFloat()).coerceIn(0f, 1f)
        }

    fun isInCalmQueue(trackId: String): Boolean = trackId in calmQueueIds
}

/**
 * Pure Kotlin playback state reducer — zero Android dependencies.
 */
object PlayerEngine {

    fun playTrack(state: PlaybackState, trackId: String): PlaybackState {
        val target = state.library.firstOrNull { it.id == trackId } ?: return state
        return state.copy(
            currentTrackId = target.id,
            positionSeconds = 0,
            durationSeconds = target.durationSeconds,
            isPlaying = true
        )
    }

    fun togglePlayPause(state: PlaybackState): PlaybackState {
        if (state.currentTrack == null) return state
        return state.copy(isPlaying = !state.isPlaying)
    }

    fun seekToFraction(state: PlaybackState, fraction: Float): PlaybackState {
        val dur = state.activeDurationSeconds
        val targetSec = (dur * fraction.coerceIn(0f, 1f)).toInt()
        return state.copy(positionSeconds = targetSec)
    }

    fun next(state: PlaybackState, random: Random = Random.Default): PlaybackState {
        if (state.library.isEmpty()) return state
        val currentIdx = state.currentTrackId?.let { id ->
            state.library.indexOfFirst { it.id == id }
        }?.coerceAtLeast(0) ?: 0
        val nextIdx = if (state.shuffleEnabled && state.library.size > 1) {
            val candidates = state.library.indices.filter { it != currentIdx }
            candidates[random.nextInt(candidates.size)]
        } else {
            (currentIdx + 1) % state.library.size
        }
        val target = state.library[nextIdx]
        return state.copy(
            currentTrackId = target.id,
            positionSeconds = 0,
            durationSeconds = target.durationSeconds,
            isPlaying = true
        )
    }

    fun previous(state: PlaybackState): PlaybackState {
        if (state.library.isEmpty()) return state
        if (state.positionSeconds > 4) {
            return state.copy(positionSeconds = 0)
        }
        val currentIdx = state.currentTrackId?.let { id ->
            state.library.indexOfFirst { it.id == id }
        }?.coerceAtLeast(0) ?: 0
        val prevIdx = if (currentIdx == 0) state.library.lastIndex else currentIdx - 1
        val target = state.library[prevIdx]
        return state.copy(
            currentTrackId = target.id,
            positionSeconds = 0,
            durationSeconds = target.durationSeconds,
            isPlaying = true
        )
    }

    fun shuffleAndPlay(state: PlaybackState, random: Random = Random.Default): PlaybackState {
        if (state.library.isEmpty()) return state
        val picked = state.library[random.nextInt(state.library.size)]
        return state.copy(
            shuffleEnabled = true,
            currentTrackId = picked.id,
            positionSeconds = 0,
            durationSeconds = picked.durationSeconds,
            isPlaying = true
        )
    }

    fun toggleShuffle(state: PlaybackState): PlaybackState =
        state.copy(shuffleEnabled = !state.shuffleEnabled)

    fun cycleRepeat(state: PlaybackState): PlaybackState {
        val nextMode = when (state.repeatMode) {
            RepeatMode.OFF -> RepeatMode.ALL
            RepeatMode.ALL -> RepeatMode.ONE
            RepeatMode.ONE -> RepeatMode.OFF
        }
        return state.copy(repeatMode = nextMode)
    }

    fun toggleCalmQueue(state: PlaybackState, trackId: String): PlaybackState {
        val updated = if (trackId in state.calmQueueIds) {
            state.calmQueueIds.filterNot { it == trackId }
        } else {
            state.calmQueueIds + trackId
        }
        return state.copy(calmQueueIds = updated)
    }

    fun addToCalmQueue(state: PlaybackState, trackId: String): PlaybackState {
        if (trackId in state.calmQueueIds) return state
        return state.copy(calmQueueIds = state.calmQueueIds + trackId)
    }

    fun removeFromCalmQueue(state: PlaybackState, trackId: String): PlaybackState =
        state.copy(calmQueueIds = state.calmQueueIds.filterNot { it == trackId })
}
