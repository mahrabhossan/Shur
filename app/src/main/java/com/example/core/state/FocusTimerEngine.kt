package com.example.core.state

import com.example.core.model.Track

enum class TimerPreset(
    val focusMinutes: Int,
    val breakMinutes: Int
) {
    FOCUS_25_5(focusMinutes = 25, breakMinutes = 5),
    DEEP_50_10(focusMinutes = 50, breakMinutes = 10),
    CUSTOM(focusMinutes = 25, breakMinutes = 5);

    val minutes: Int get() = focusMinutes
    val totalSeconds: Int get() = focusMinutes * 60
}

enum class TimerPhase {
    FOCUS,
    BREAK
}

enum class BreakAudioMode(val storageKey: String) {
    PAUSE("pause"),
    FADE("fade");

    companion object {
        fun fromStorageKey(key: String?): BreakAudioMode =
            entries.firstOrNull { it.storageKey == key } ?: PAUSE
    }
}

enum class FocusTimerEvent {
    ENTERED_BREAK,
    BREAK_FINISHED,
    FOCUS_SECOND_LOGGED
}

data class FocusPlaylistOption(
    val key: String,
    val label: String,
    val subtitle: String,
    val trackCount: Int
)

data class FocusTimerTickResult(
    val state: FocusTimerState,
    val event: FocusTimerEvent? = null,
    val shouldPersistFocusSeconds: Boolean = false
)

data class FocusTimerState(
    val selectedPreset: TimerPreset = TimerPreset.FOCUS_25_5,
    val phase: TimerPhase = TimerPhase.FOCUS,
    val customFocusMinutes: Int = 25,
    val customBreakMinutes: Int = 5,
    val remainingSeconds: Int = TimerPreset.FOCUS_25_5.totalSeconds,
    val isRunning: Boolean = false,
    val sessionNumber: Int = 1,
    val totalSessions: Int = 4,
    val breakAudioMode: BreakAudioMode = BreakAudioMode.PAUSE,
    val playlistKey: String = PLAYLIST_KEY_CALM_QUEUE,
    val todayFocusSeconds: Int = 0,
    val dailyFocusSeconds: Map<String, Int> = emptyMap(),
    val elapsedFocusSecondsThisTickBatch: Int = 0
) {
    val activeFocusMinutes: Int
        get() = when (selectedPreset) {
            TimerPreset.FOCUS_25_5 -> TimerPreset.FOCUS_25_5.focusMinutes
            TimerPreset.DEEP_50_10 -> TimerPreset.DEEP_50_10.focusMinutes
            TimerPreset.CUSTOM -> customFocusMinutes.coerceIn(MIN_FOCUS_MINUTES, MAX_FOCUS_MINUTES)
        }

    val activeBreakMinutes: Int
        get() = when (selectedPreset) {
            TimerPreset.FOCUS_25_5 -> TimerPreset.FOCUS_25_5.breakMinutes
            TimerPreset.DEEP_50_10 -> TimerPreset.DEEP_50_10.breakMinutes
            TimerPreset.CUSTOM -> customBreakMinutes.coerceIn(MIN_BREAK_MINUTES, MAX_BREAK_MINUTES)
        }

    val currentPhaseTotalSeconds: Int
        get() = when (phase) {
            TimerPhase.FOCUS -> activeFocusMinutes * 60
            TimerPhase.BREAK -> activeBreakMinutes * 60
        }

    val formattedRemaining: String
        get() = TimeFormatter.formatDuration(remainingSeconds, zeroPadMinutes = true)

    val todayFocusMinutes: Int
        get() = todayFocusSeconds / 60

    val progressFraction: Float
        get() {
            val total = currentPhaseTotalSeconds.coerceAtLeast(1)
            return 1f - (remainingSeconds.toFloat() / total.toFloat()).coerceIn(0f, 1f)
        }

    companion object {
        const val PLAYLIST_KEY_CALM_QUEUE = "calm_queue"
        const val PLAYLIST_KEY_ALL = "all"
        const val PLAYLIST_PREFIX_ALBUM = "album:"
        const val PLAYLIST_PREFIX_FOLDER = "folder:"
        const val MIN_FOCUS_MINUTES = 1
        const val MAX_FOCUS_MINUTES = 180
        const val MIN_BREAK_MINUTES = 1
        const val MAX_BREAK_MINUTES = 60
    }
}

/**
 * Pure Kotlin study timer reducer and daily focus log helper — zero Android dependencies.
 */
object FocusTimerEngine {

    fun selectPreset(state: FocusTimerState, preset: TimerPreset): FocusTimerState {
        val updated = state.copy(
            selectedPreset = preset,
            phase = TimerPhase.FOCUS,
            isRunning = false
        )
        return updated.copy(remainingSeconds = updated.currentPhaseTotalSeconds)
    }

    fun updateCustomFocusMinutes(state: FocusTimerState, minutes: Int): FocusTimerState {
        val clamped = minutes.coerceIn(FocusTimerState.MIN_FOCUS_MINUTES, FocusTimerState.MAX_FOCUS_MINUTES)
        val updated = state.copy(
            selectedPreset = TimerPreset.CUSTOM,
            customFocusMinutes = clamped
        )
        return if (updated.phase == TimerPhase.FOCUS && !updated.isRunning) {
            updated.copy(remainingSeconds = clamped * 60)
        } else {
            updated
        }
    }

    fun updateCustomBreakMinutes(state: FocusTimerState, minutes: Int): FocusTimerState {
        val clamped = minutes.coerceIn(FocusTimerState.MIN_BREAK_MINUTES, FocusTimerState.MAX_BREAK_MINUTES)
        val updated = state.copy(
            selectedPreset = TimerPreset.CUSTOM,
            customBreakMinutes = clamped
        )
        return if (updated.phase == TimerPhase.BREAK && !updated.isRunning) {
            updated.copy(remainingSeconds = clamped * 60)
        } else {
            updated
        }
    }

    fun setBreakAudioMode(state: FocusTimerState, mode: BreakAudioMode): FocusTimerState =
        state.copy(breakAudioMode = mode)

    fun setPlaylistKey(state: FocusTimerState, key: String): FocusTimerState =
        state.copy(playlistKey = key)

    fun switchPhase(state: FocusTimerState, targetPhase: TimerPhase, keepRunning: Boolean = false): FocusTimerState {
        val updated = state.copy(
            phase = targetPhase,
            isRunning = keepRunning
        )
        return updated.copy(remainingSeconds = updated.currentPhaseTotalSeconds)
    }

    fun toggleStartPause(state: FocusTimerState): FocusTimerState {
        val resetIfDone = if (state.remainingSeconds <= 0) state.currentPhaseTotalSeconds else state.remainingSeconds
        return state.copy(
            remainingSeconds = resetIfDone,
            isRunning = !state.isRunning
        )
    }

    fun reset(state: FocusTimerState): FocusTimerState =
        state.copy(
            remainingSeconds = state.currentPhaseTotalSeconds,
            isRunning = false,
            elapsedFocusSecondsThisTickBatch = 0
        )

    fun tickOneSecond(state: FocusTimerState): FocusTimerState =
        tickOneSecondWithEvent(state).state

    fun tickOneSecondWithEvent(
        state: FocusTimerState,
        dateKey: String = ""
    ): FocusTimerTickResult {
        if (!state.isRunning) return FocusTimerTickResult(state)

        val nextRemaining = (state.remainingSeconds - 1).coerceAtLeast(0)
        val loggedFocus = state.phase == TimerPhase.FOCUS
        val nextTodaySeconds = if (loggedFocus) state.todayFocusSeconds + 1 else state.todayFocusSeconds
        val nextBatch = if (loggedFocus) state.elapsedFocusSecondsThisTickBatch + 1 else state.elapsedFocusSecondsThisTickBatch
        val nextHistory = if (loggedFocus && dateKey.isNotBlank()) {
            state.dailyFocusSeconds + (dateKey to nextTodaySeconds)
        } else {
            state.dailyFocusSeconds
        }
        val persistMilestone = loggedFocus && (nextBatch >= 15 || nextRemaining == 0)

        if (nextRemaining <= 0) {
            return if (state.phase == TimerPhase.FOCUS) {
                val breakState = state.copy(
                    phase = TimerPhase.BREAK,
                    remainingSeconds = state.activeBreakMinutes * 60,
                    isRunning = true,
                    todayFocusSeconds = nextTodaySeconds,
                    dailyFocusSeconds = nextHistory,
                    elapsedFocusSecondsThisTickBatch = 0
                )
                FocusTimerTickResult(
                    state = breakState,
                    event = FocusTimerEvent.ENTERED_BREAK,
                    shouldPersistFocusSeconds = true
                )
            } else {
                val nextSession = (state.sessionNumber % state.totalSessions) + 1
                val nextFocusState = state.copy(
                    phase = TimerPhase.FOCUS,
                    remainingSeconds = state.activeFocusMinutes * 60,
                    isRunning = false,
                    sessionNumber = nextSession,
                    elapsedFocusSecondsThisTickBatch = 0
                )
                FocusTimerTickResult(
                    state = nextFocusState,
                    event = FocusTimerEvent.BREAK_FINISHED,
                    shouldPersistFocusSeconds = false
                )
            }
        }

        val updated = state.copy(
            remainingSeconds = nextRemaining,
            todayFocusSeconds = nextTodaySeconds,
            dailyFocusSeconds = nextHistory,
            elapsedFocusSecondsThisTickBatch = if (persistMilestone) 0 else nextBatch
        )
        return FocusTimerTickResult(
            state = updated,
            event = if (loggedFocus) FocusTimerEvent.FOCUS_SECOND_LOGGED else null,
            shouldPersistFocusSeconds = persistMilestone
        )
    }

    fun buildPlaylistOptions(
        library: List<Track>,
        calmQueueIds: List<String>
    ): List<FocusPlaylistOption> {
        val calmCount = calmQueueIds.count { id -> library.any { it.id == id } }
        val options = mutableListOf(
            FocusPlaylistOption(
                key = FocusTimerState.PLAYLIST_KEY_CALM_QUEUE,
                label = "Calm queue",
                subtitle = "Bookmarked study tracks",
                trackCount = calmCount
            ),
            FocusPlaylistOption(
                key = FocusTimerState.PLAYLIST_KEY_ALL,
                label = "All local songs",
                subtitle = "Entire device library",
                trackCount = library.size
            )
        )

        LibraryFilter.groupAlbums(library, "").forEach { album ->
            options.add(
                FocusPlaylistOption(
                    key = "${FocusTimerState.PLAYLIST_PREFIX_ALBUM}${album.name}",
                    label = album.name,
                    subtitle = "Album · ${album.artist}",
                    trackCount = album.tracks.size
                )
            )
        }

        LibraryFilter.groupFolders(library, "").forEach { folder ->
            options.add(
                FocusPlaylistOption(
                    key = "${FocusTimerState.PLAYLIST_PREFIX_FOLDER}${folder.name}",
                    label = folder.name,
                    subtitle = "Folder",
                    trackCount = folder.tracks.size
                )
            )
        }
        return options
    }

    fun resolvePlaylistTracks(
        library: List<Track>,
        calmQueueIds: List<String>,
        playlistKey: String
    ): List<Track> = when {
        playlistKey == FocusTimerState.PLAYLIST_KEY_CALM_QUEUE -> {
            calmQueueIds.mapNotNull { id -> library.firstOrNull { it.id == id } }
                .ifEmpty { emptyList() }
        }

        playlistKey == FocusTimerState.PLAYLIST_KEY_ALL -> library

        playlistKey.startsWith(FocusTimerState.PLAYLIST_PREFIX_ALBUM) -> {
            val albumName = playlistKey.removePrefix(FocusTimerState.PLAYLIST_PREFIX_ALBUM)
            library.filter { it.album == albumName }
        }

        playlistKey.startsWith(FocusTimerState.PLAYLIST_PREFIX_FOLDER) -> {
            val folderName = playlistKey.removePrefix(FocusTimerState.PLAYLIST_PREFIX_FOLDER)
            library.filter { it.folder == folderName }
        }

        else -> emptyList()
    }

    fun encodeDailyHistory(history: Map<String, Int>, maxDays: Int = 30): String =
        history.entries
            .filter { it.key.isNotBlank() && it.value > 0 }
            .sortedByDescending { it.key }
            .take(maxDays)
            .joinToString(";") { "${it.key}:${it.value}" }

    fun decodeDailyHistory(raw: String): Map<String, Int> {
        if (raw.isBlank()) return emptyMap()
        val result = linkedMapOf<String, Int>()
        raw.split(";").forEach { entry ->
            val parts = entry.split(":")
            if (parts.size == 2) {
                val date = parts[0].trim()
                val seconds = parts[1].trim().toIntOrNull()
                if (date.isNotBlank() && seconds != null && seconds > 0) {
                    result[date] = seconds
                }
            }
        }
        return result
    }
}
