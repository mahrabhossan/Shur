package com.example.ui

import android.Manifest
import android.annotation.SuppressLint
import android.app.Application
import android.content.ComponentName
import android.content.pm.PackageManager
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.SystemClock
import android.util.Log
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.common.Timeline
import androidx.media3.session.MediaController
import androidx.media3.session.SessionCommand
import androidx.media3.session.SessionToken
import com.example.ai.ThemeGeneratorRepository
import com.example.core.model.CustomThemeJsonEngine
import com.example.core.model.CustomThemeValidationResult
import com.example.core.model.GeneratedThemeDraft
import com.example.core.model.ShurColorPresetSpec
import com.example.core.model.ShurPresets
import com.example.core.model.ShurStyleId
import com.example.core.model.ShurThemeId
import com.example.core.model.ShurThemeSpec
import com.example.core.model.ThemeContrastReport
import com.example.core.model.Track
import com.example.core.state.AudioFingerprintEngine
import com.example.core.state.AudioMoodEngine
import com.example.core.state.BreakAudioMode
import com.example.core.state.FilteredLibraryCatalog
import com.example.core.state.FocusPlaylistOption
import com.example.core.state.FocusSessionRecord
import com.example.core.state.FocusTimerEngine
import com.example.core.state.FocusTimerEvent
import com.example.core.state.FocusTimerState
import com.example.core.state.IdentifyState
import com.example.core.state.IdentifyStatus
import com.example.core.state.FAVORITES_PLAYLIST_ID
import com.example.core.state.LibraryAnalysisProgress
import com.example.core.state.LibraryFilter
import com.example.core.state.LibraryLoadState
import com.example.core.state.LibrarySortConfig
import com.example.core.state.LibrarySortOption
import com.example.core.state.LibraryTab
import com.example.core.state.CachedLyrics
import com.example.core.state.ListeningEvent
import com.example.core.state.ListeningEventType
import com.example.core.state.LyricsCandidate
import com.example.core.state.LyricsEngine
import com.example.core.state.LyricsLoadStatus
import com.example.core.state.LyricsUiState
import com.example.core.state.MiniPlayerState
import com.example.core.state.MyStatsSummary
import com.example.core.state.NoiseLevel
import com.example.core.state.PlaybackProgressState
import com.example.core.state.PlaybackState
import com.example.core.state.PlayerEngine
import com.example.core.state.PlaylistEngine
import com.example.core.state.RecognitionTestEngine
import com.example.core.state.RecognitionTestRunState
import com.example.core.state.RecognitionTrial
import com.example.core.state.RepeatMode
import com.example.core.state.SleepTimerEngine
import com.example.core.state.SleepTimerState
import com.example.core.state.StatsEngine
import com.example.core.state.TimerPhase
import com.example.core.state.TimerPreset
import com.example.core.state.TrackAudioFeatures
import com.example.core.state.UserPlaylist
import com.example.data.AudioAnalysisRepository
import com.example.data.FocusPreferencesRepository
import com.example.data.LocalAudioAnalyzer
import com.example.data.LrclibApiClient
import com.example.data.MediaStoreAudioRepository
import com.example.data.PlaylistRepository
import com.example.data.ThemePreferencesRepository
import com.example.online.YouTubeAudioSource
import com.example.playback.PlaybackServiceContract
import com.example.playback.ShurMediaService
import com.example.ui.screens.OnlineUiState
import com.google.common.util.concurrent.ListenableFuture
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import kotlin.math.sqrt
import kotlin.random.Random

sealed interface ThemeGenerationUiState {
    data object Idle : ThemeGenerationUiState
    data object Loading : ThemeGenerationUiState
    data class Preview(
        val draft: GeneratedThemeDraft,
        val spec: ShurThemeSpec,
        val contrast: ThemeContrastReport,
        val rawJson: String,
        val prompt: String
    ) : ThemeGenerationUiState

    data class Error(
        val message: String,
        val rawJson: String = "",
        val contrast: ThemeContrastReport? = null
    ) : ThemeGenerationUiState
}

data class ThemeUiState(
    val selectedStyleId: ShurStyleId = ShurStyleId.WARM_PAPER,
    val selectedPresetId: String = ShurPresets.defaultPresetIdForStyle(ShurStyleId.WARM_PAPER),
    val availablePresets: List<ShurColorPresetSpec> = ShurPresets.WarmPaperPresets,
    val selectedThemeId: ShurThemeId = ShurThemeId.MINIMAL,
    val selectedSavedCustomId: String? = null,
    val savedCustomThemes: List<GeneratedThemeDraft> = emptyList(),
    val customThemePrompt: String = "",
    val customTheme: ShurThemeSpec? = null,
    val currentHourOfDay: Int = 12,
    val activeSpec: ShurThemeSpec = ShurPresets.resolveStyledTheme(
        ShurStyleId.WARM_PAPER,
        ShurPresets.defaultPresetIdForStyle(ShurStyleId.WARM_PAPER)
    ),
    val generationState: ThemeGenerationUiState = ThemeGenerationUiState.Idle,
    val hasLoadedTheme: Boolean = false
) {
    val isAutoDaytime: Boolean
        get() = ShurPresets.isDaytime(currentHourOfDay)

    val customThemesForSelectedStyle: List<GeneratedThemeDraft>
        get() = savedCustomThemes.filter { draft ->
            (draft.styleId ?: ShurStyleId.WARM_PAPER) == selectedStyleId
        }
}

fun requiredAudioPermission(): String =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        Manifest.permission.READ_MEDIA_AUDIO
    } else {
        Manifest.permission.READ_EXTERNAL_STORAGE
    }

class ShurViewModel(application: Application) : AndroidViewModel(application) {

    private val themeRepository = ThemePreferencesRepository(application)
    private val themeGenerator by lazy { ThemeGeneratorRepository() }
    private val focusRepository = FocusPreferencesRepository(application)
    private val mediaStoreRepository = MediaStoreAudioRepository(application)
    private val analysisRepository = AudioAnalysisRepository(application)
    private val playlistRepository = PlaylistRepository(application)
    private val audioAnalyzer = LocalAudioAnalyzer(application)

    private val _currentHour = MutableStateFlow(Calendar.getInstance().get(Calendar.HOUR_OF_DAY))
    private val _themeGenerationState = MutableStateFlow<ThemeGenerationUiState>(ThemeGenerationUiState.Idle)

    val themeState: StateFlow<ThemeUiState> = combine(
        themeRepository.preferences,
        _currentHour,
        _themeGenerationState
    ) { saved, hour, genState ->
        val activeDraft = saved.savedCustomThemes.firstOrNull { it.id == saved.selectedSavedCustomId }
        val customSpec = activeDraft?.let { draft ->
            val rawCustom = CustomThemeJsonEngine.buildThemeSpec(draft)
            val draftStyle = draft.styleId ?: saved.selectedStyleId
            ShurPresets.applyStyleToCustomTheme(rawCustom, draftStyle)
        }
        val availablePresets = ShurPresets.presetsForStyle(saved.selectedStyleId)
        val resolved = if (saved.selectedThemeId == ShurThemeId.CUSTOM && customSpec != null) {
            customSpec
        } else {
            ShurPresets.resolveStyledTheme(saved.selectedStyleId, saved.selectedPresetId)
        }
        ThemeUiState(
            selectedStyleId = saved.selectedStyleId,
            selectedPresetId = saved.selectedPresetId,
            availablePresets = availablePresets,
            selectedThemeId = saved.selectedThemeId,
            selectedSavedCustomId = activeDraft?.id,
            savedCustomThemes = saved.savedCustomThemes,
            customThemePrompt = saved.customThemePrompt,
            customTheme = customSpec,
            currentHourOfDay = hour,
            activeSpec = resolved,
            generationState = genState,
            hasLoadedTheme = true
        )
    }.flowOn(Dispatchers.Default)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = ThemeUiState(
                currentHourOfDay = _currentHour.value,
                activeSpec = ShurPresets.resolveStyledTheme(
                    ShurStyleId.WARM_PAPER,
                    ShurPresets.defaultPresetIdForStyle(ShurStyleId.WARM_PAPER)
                )
            )
        )

    private val _playbackState = MutableStateFlow(PlaybackState())
    val playbackState: StateFlow<PlaybackState> = _playbackState.asStateFlow()

    // Isolated 500ms-ticking progress stream so only seek/timecode controls recompose during playback.
    private val _playbackProgress = MutableStateFlow(PlaybackProgressState())
    val playbackProgress: StateFlow<PlaybackProgressState> = _playbackProgress.asStateFlow()

    val miniPlayerState: StateFlow<MiniPlayerState> = _playbackState
        .map { state ->
            MiniPlayerState(
                currentTrack = state.currentTrack,
                isPlaying = state.isPlaying,
                isBuffering = state.isBuffering
            )
        }
        .distinctUntilChanged()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = MiniPlayerState()
        )

    private val _focusTimerState = MutableStateFlow(FocusTimerState())
    val focusTimerState: StateFlow<FocusTimerState> = _focusTimerState.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _libraryTab = MutableStateFlow(LibraryTab.SONGS)
    val libraryTab: StateFlow<LibraryTab> = _libraryTab.asStateFlow()

    private val _librarySort = MutableStateFlow(LibrarySortConfig())
    val librarySort: StateFlow<LibrarySortConfig> = _librarySort.asStateFlow()

    private val _lyricsState = MutableStateFlow(LyricsUiState())
    val lyricsState: StateFlow<LyricsUiState> = _lyricsState.asStateFlow()

    val playlists: StateFlow<List<UserPlaylist>> = playlistRepository.playlists
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = emptyList()
        )

    val savedTracks: StateFlow<List<Track>> = playlistRepository.savedTracks
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = emptyList()
        )

    val favoriteTrackIds: StateFlow<Set<String>> = playlists
        .map { list ->
            list.firstOrNull { it.id == FAVORITES_PLAYLIST_ID }
                ?.tracks
                ?.map { it.id }
                ?.toSet()
                .orEmpty()
        }
        .distinctUntilChanged()
        .flowOn(Dispatchers.Default)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = emptySet()
        )

    private val playCountsByTrackId: StateFlow<Map<String, Int>> = analysisRepository.listeningEvents
        .map { events ->
            val counts = HashMap<String, Int>()
            for (event in events) {
                if (event.eventType == ListeningEventType.PLAY) {
                    counts[event.trackId] = (counts[event.trackId] ?: 0) + 1
                }
            }
            counts
        }
        .distinctUntilChanged()
        .flowOn(Dispatchers.Default)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = emptyMap()
        )

    val libraryCatalogState: StateFlow<FilteredLibraryCatalog> = combine(
        _playbackState.map { it.library }.distinctUntilChanged(),
        _searchQuery,
        _librarySort,
        playCountsByTrackId
    ) { library, query, sortConfig, playCounts ->
        LibraryFilter.buildCatalog(
            tracks = library,
            query = query,
            sortConfig = sortConfig,
            playCountsByTrackId = playCounts
        )
    }.flowOn(Dispatchers.Default)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = FilteredLibraryCatalog()
        )

    val focusPlaylistOptions: StateFlow<List<FocusPlaylistOption>> = combine(
        _playbackState.map { it.library }.distinctUntilChanged(),
        _playbackState.map { it.calmQueueIds }.distinctUntilChanged()
    ) { library, calmIds ->
        FocusTimerEngine.buildPlaylistOptions(library = library, calmQueueIds = calmIds)
    }.flowOn(Dispatchers.Default)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = emptyList()
        )

    val recentFocusDays: StateFlow<List<Triple<String, String, Int>>> = _focusTimerState
        .map { it.dailyFocusSeconds }
        .distinctUntilChanged()
        .map { history -> FocusPreferencesRepository.recentDayEntries(history, days = 7) }
        .flowOn(Dispatchers.Default)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = FocusPreferencesRepository.recentDayEntries(emptyMap(), days = 7)
        )

    private val _identifyState = MutableStateFlow(IdentifyState())
    val identifyState: StateFlow<IdentifyState> = _identifyState.asStateFlow()

    private val _playbackErrors = MutableSharedFlow<String?>(extraBufferCapacity = 1)
    val playbackErrors: SharedFlow<String?> = _playbackErrors.asSharedFlow()

    private val _playbackMessages = MutableSharedFlow<String>(extraBufferCapacity = 2)
    val playbackMessages: SharedFlow<String> = _playbackMessages.asSharedFlow()

    val audioFeatures: StateFlow<Map<String, TrackAudioFeatures>> = analysisRepository.featuresMap
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = emptyMap()
        )

    private val _analysisProgress = MutableStateFlow(LibraryAnalysisProgress())
    val analysisProgress: StateFlow<LibraryAnalysisProgress> = _analysisProgress.asStateFlow()

    val recognitionTrials: StateFlow<List<RecognitionTrial>> = analysisRepository.recognitionTrials
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = emptyList()
        )

    private val _testRunState = MutableStateFlow(RecognitionTestRunState())
    val testRunState: StateFlow<RecognitionTestRunState> = _testRunState.asStateFlow()

    private val _onlineState = MutableStateFlow(OnlineUiState())
    val onlineState: StateFlow<OnlineUiState> = _onlineState.asStateFlow()

    val myStatsSummary: StateFlow<MyStatsSummary> = combine(
        analysisRepository.listeningEvents,
        analysisRepository.focusSessions,
        _focusTimerState.map { it.dailyFocusSeconds }.distinctUntilChanged()
    ) { events, sessions, dailyFocus ->
        StatsEngine.computeSummary(
            events = events,
            focusSessions = sessions,
            weekDays = buildWeekDayPairs(days = 7),
            dailyFocusSecondsFallback = dailyFocus
        )
    }.flowOn(Dispatchers.Default)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = StatsEngine.computeSummary(
                events = emptyList(),
                focusSessions = emptyList(),
                weekDays = buildWeekDayPairs(days = 7),
                dailyFocusSecondsFallback = emptyMap()
            )
        )

    private var controllerFuture: ListenableFuture<MediaController>? = null
    private var mediaController: MediaController? = null
    private var pendingSleepCommand: Pair<SessionCommand, Bundle>? = null
    private var scanJob: Job? = null
    private var queueLoadJob: Job? = null
    private var calmBuildJob: Job? = null
    private var similarJob: Job? = null
    private var identifyJob: Job? = null
    private var testTrialJob: Job? = null
    private var volumeFadeJob: Job? = null
    private var analysisJob: Job? = null
    private var onlineSearchJob: Job? = null
    private var onlineSuggestionJob: Job? = null
    private var activeOnlineSearchQuery: String? = null
    private var onlinePlayJob: Job? = null
    private var onlineRetryJob: Job? = null
    private var activeOnlinePlayTrackId: String? = null
    private var onlinePreloadJob: Job? = null
    private var onlineNextPreloadJob: Job? = null
    private var onlineAutoplayJob: Job? = null
    private var onlineAutoplayForId: String? = null
    private var lyricsLoadJob: Job? = null
    private var lyricsSearchJob: Job? = null
    private val onlineRetryCounts = HashMap<String, Int>()
    private var mixedPlaybackQueue: List<Track> = emptyList()
    private var mixedPlaybackIndex: Int = -1
    private var isSavingCustomTheme = false
    private val lastTapMsByAction = HashMap<String, Long>()
    private val playedOnlineHistory = LinkedHashSet<String>()
    @Volatile
    private var libraryTrackById: Map<String, Track> = emptyMap()

    // Local offline stats tracking state (never sent over the network)
    private var lastObservedMediaId: String? = null
    private var playTransitionSeq: Long = 0L
    private var lastLoggedPlayToken: String? = null
    private var lastPollElapsedMs: Long = 0L
    private var pendingListenMs: Long = 0L
    private var pendingListenTrackId: String? = null
    private var pendingListenDuringFocus: Boolean = false
    private var outgoingTrackDurationMs: Long = 0L
    private var outgoingTrackPositionMs: Long = 0L
    private var activeFocusSessionStartMs: Long? = null
    private var activeFocusSessionSeconds: Int = 0
    private val statsWriteScope = CoroutineScope(Dispatchers.IO)

    private val controllerListener = object : MediaController.Listener {
        override fun onExtrasChanged(controller: MediaController, extras: Bundle) {
            updateSleepTimerFromExtras(extras)
        }
    }

    private val playerListener = object : Player.Listener {
        override fun onIsPlayingChanged(isPlaying: Boolean) {
            val controller = mediaController
            if (isPlaying) {
                val activeId = controller?.currentMediaItem?.mediaId ?: lastObservedMediaId
                if (activeId != null) {
                    lastObservedMediaId = activeId
                    if (pendingListenTrackId != activeId) {
                        flushPendingListenTime(force = true)
                        pendingListenTrackId = activeId
                        pendingListenDuringFocus = isFocusAudioActive()
                    }
                    recordPlayIfNeeded(activeId)
                }
                lastPollElapsedMs = SystemClock.elapsedRealtime()
            } else {
                val now = SystemClock.elapsedRealtime()
                if (lastPollElapsedMs > 0L && pendingListenTrackId != null) {
                    pendingListenMs += (now - lastPollElapsedMs).coerceIn(0L, 1_500L)
                }
                flushPendingListenTime(force = true)
                lastPollElapsedMs = 0L
            }
            syncFromController()
        }

        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            val controller = mediaController
            val outgoingId = lastObservedMediaId
            if (outgoingId != null) {
                val now = SystemClock.elapsedRealtime()
                if (lastPollElapsedMs > 0L && pendingListenTrackId == outgoingId) {
                    pendingListenMs += (now - lastPollElapsedMs).coerceIn(0L, 1_500L)
                }
                flushPendingListenTime(force = true)

                if (reason == Player.MEDIA_ITEM_TRANSITION_REASON_SEEK) {
                    val trackFallbackDurMs = resolveTrackDurationSeconds(outgoingId) * 1000L
                    val totalDurMs = outgoingTrackDurationMs.takeIf { it > 0L } ?: trackFallbackDurMs
                    val nearEndThresholdMs = if (totalDurMs > 0L) (totalDurMs * 0.90).toLong() else Long.MAX_VALUE
                    val skippedEarly = totalDurMs <= 0L || outgoingTrackPositionMs < nearEndThresholdMs
                    if (skippedEarly) {
                        recordSkipEvent(outgoingId, duringFocus = isFocusAudioActive())
                    }
                }
            }

            playTransitionSeq++
            val newId = mediaItem?.mediaId
            lastObservedMediaId = newId
            outgoingTrackPositionMs = 0L
            outgoingTrackDurationMs = 0L
            pendingListenTrackId = newId
            pendingListenMs = 0L
            pendingListenDuringFocus = isFocusAudioActive()
            lastPollElapsedMs = if (controller?.isPlaying == true) SystemClock.elapsedRealtime() else 0L

            if (newId != null) {
                if (YouTubeAudioSource.isYouTubeTrack(newId)) {
                    playedOnlineHistory.add(newId)
                }
                if (controller?.isPlaying == true) {
                    recordPlayIfNeeded(newId)
                }
            }
            syncFromController()

            if (newId != null && controller != null) {
                if (YouTubeAudioSource.isYouTubeTrack(newId)) {
                    val activeUri = controller.currentMediaItem?.localConfiguration?.uri?.toString().orEmpty()
                    if (activeUri.isNotBlank() && YouTubeAudioSource.isStreamUrlExpired(activeUri)) {
                        Log.w("ShurViewModel", "Preloaded YouTube URL for $newId expired; refreshing before playback")
                        YouTubeAudioSource.invalidateStreamCache(newId)
                        retryOnlineStreamWithFreshUrl(
                            trackId = newId,
                            resumePositionMs = 0L,
                            isRetry = false,
                            causeHttpCode = null
                        )
                        return
                    }
                }
                preloadNextQueuedOnlineStream(controller)
                maybeEnqueueAutoplayAhead(controller, currentTrackId = newId)
            }
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            syncFromController()
            val controller = mediaController
            if (playbackState == Player.STATE_READY && controller != null) {
                val activeId = controller.currentMediaItem?.mediaId ?: _playbackState.value.currentTrackId
                if (activeId != null && YouTubeAudioSource.isYouTubeTrack(activeId)) {
                    onlineRetryCounts.remove(activeId)
                }
            } else if (playbackState == Player.STATE_ENDED && controller != null) {
                if (mixedPlaybackQueue.isNotEmpty() && controller.repeatMode != Player.REPEAT_MODE_ONE) {
                    val hasNextInMixed = mixedPlaybackIndex + 1 < mixedPlaybackQueue.size
                    if (hasNextInMixed) {
                        advanceMixedQueue(delta = 1)
                        return
                    } else if (controller.repeatMode == Player.REPEAT_MODE_ALL) {
                        mixedPlaybackIndex = -1
                        advanceMixedQueue(delta = 1)
                        return
                    }
                }
                val activeId = controller.currentMediaItem?.mediaId ?: _playbackState.value.currentTrackId
                if (activeId != null &&
                    YouTubeAudioSource.isYouTubeTrack(activeId) &&
                    _onlineState.value.autoplayEnabled &&
                    controller.repeatMode == Player.REPEAT_MODE_OFF &&
                    !controller.hasNextMediaItem()
                ) {
                    resolveOnlineTrack(activeId)?.let { track ->
                        scheduleOnlineAutoplay(track, playImmediatelyIfEnded = true)
                    }
                }
            }
        }

        override fun onShuffleModeEnabledChanged(shuffleModeEnabled: Boolean) {
            syncFromController()
        }

        override fun onRepeatModeChanged(repeatMode: Int) {
            syncFromController()
        }

        override fun onTimelineChanged(timeline: Timeline, reason: Int) {
            syncFromController()
        }

        override fun onPlaybackParametersChanged(playbackParameters: PlaybackParameters) {
            val speed = SleepTimerEngine.clampSpeed(playbackParameters.speed)
            if (_playbackState.value.playbackSpeed != speed) {
                _playbackState.value = _playbackState.value.copy(playbackSpeed = speed)
            }
        }

        override fun onPlayerError(error: PlaybackException) {
            val controller = mediaController
            val currentId = controller?.currentMediaItem?.mediaId ?: _playbackState.value.currentTrackId
            val isOnline = YouTubeAudioSource.isYouTubeTrack(currentId)
            val httpCode = YouTubeAudioSource.extractHttpStatusCode(error)
            val rootCause = error.cause
            Log.e(
                "ShurViewModel",
                "Playback error: track=$currentId errorCode=${error.errorCodeName} httpCode=${httpCode ?: "none"} cause=${rootCause?.javaClass?.simpleName}: ${rootCause?.message}",
                error
            )
            if (isOnline && currentId != null) {
                // Drop stale/403 stream URL immediately so the retry fetches a brand-new URL.
                YouTubeAudioSource.invalidateStreamCache(currentId)
                val attemptsUsed = onlineRetryCounts[currentId] ?: 0
                if (attemptsUsed < YouTubeAudioSource.MAX_STREAM_RETRIES) {
                    val resumePos = controller?.currentPosition?.takeIf { it > 2_000L } ?: 0L
                    Log.w(
                        "ShurViewModel",
                        "Retrying YouTube stream for $currentId (attempt ${attemptsUsed + 1}/${YouTubeAudioSource.MAX_STREAM_RETRIES}, httpCode=${httpCode ?: "none"})"
                    )
                    retryOnlineStreamWithFreshUrl(
                        trackId = currentId,
                        resumePositionMs = resumePos,
                        isRetry = true,
                        causeHttpCode = httpCode
                    )
                    return
                }
            }
            val title = _playbackState.value.currentTrack?.title
            val httpSuffix = if (httpCode != null) " (HTTP $httpCode)" else ""
            val detail = error.errorCodeName.takeIf { it.isNotBlank() }
            val message = when {
                isOnline && !title.isNullOrBlank() -> "Could not stream \"$title\"$httpSuffix. Try playing it again."
                !title.isNullOrBlank() && detail != null -> "Could not play \"$title\" ($detail)"
                !title.isNullOrBlank() -> "Could not play \"$title\""
                else -> null
            }
            if (isOnline && message != null) {
                _onlineState.value = _onlineState.value.copy(
                    loadingTrackId = null,
                    errorMessage = message
                )
            }
            _playbackErrors.tryEmit(message)
            syncFromController()
        }
    }

    init {
        connectMediaController()
        restoreCalmQueue()
        restoreFocusPreferences()
        viewModelScope.launch { playlistRepository.ensureFavoritesExists() }
        observeFingerprintIndexCount()
        checkAndScanLibrary()
        startPositionPoller()
        startFocusTicker()
        startClockWatcher()
    }

    private fun observeFingerprintIndexCount() {
        viewModelScope.launch {
            analysisRepository.indexedTrackCount.collect { count ->
                _identifyState.value = _identifyState.value.copy(
                    indexedTrackCount = count,
                    totalTrackCount = _playbackState.value.library.size
                )
            }
        }
    }

    fun ensureMediaControllerConnected() {
        val controller = mediaController
        if (controller != null && controller.isConnected) {
            syncFromController()
            return
        }
        val future = controllerFuture
        if (future == null || future.isDone || future.isCancelled) {
            connectMediaController()
        }
    }

    private fun connectMediaController() {
        val app = getApplication<Application>()
        val token = SessionToken(app, ComponentName(app, ShurMediaService::class.java))
        val future = MediaController.Builder(app, token)
            .setListener(controllerListener)
            .buildAsync()
        controllerFuture = future
        future.addListener(
            {
                try {
                    val controller = future.get()
                    mediaController?.removeListener(playerListener)
                    mediaController = controller
                    controller.addListener(playerListener)

                    // Apply persisted speed only if service has not already started playback.
                    val savedSpeed = _playbackState.value.playbackSpeed
                    if (controller.mediaItemCount == 0 && !controller.isPlaying &&
                        savedSpeed != SleepTimerEngine.DEFAULT_SPEED
                    ) {
                        controller.setPlaybackSpeed(savedSpeed)
                    }

                    val activeId = controller.currentMediaItem?.mediaId
                    if (activeId != null) {
                        lastObservedMediaId = activeId
                        if (YouTubeAudioSource.isYouTubeTrack(activeId)) {
                            playedOnlineHistory.add(activeId)
                        }
                    }
                    syncFromController()
                    updateSleepTimerFromExtras(controller.sessionExtras)
                    controller.sendCustomCommand(PlaybackServiceContract.CMD_GET_STATE, Bundle.EMPTY)
                    pendingSleepCommand?.let { (cmd, args) ->
                        pendingSleepCommand = null
                        sendSleepCommand(cmd, args)
                    }
                    if (activeId != null) {
                        maybeEnqueueAutoplayAhead(controller, activeId)
                    }
                } catch (e: Exception) {
                    Log.w("ShurViewModel", "MediaController connection unavailable", e)
                }
            },
            ContextCompat.getMainExecutor(app)
        )
    }

    private fun restoreCalmQueue() {
        viewModelScope.launch {
            val saved = themeRepository.preferences.first()
            _playbackState.value = _playbackState.value.copy(calmQueueIds = saved.calmQueueIds)
        }
    }

    private fun startPositionPoller() {
        viewModelScope.launch {
            while (isActive) {
                delay(500L)
                val controller = mediaController ?: continue
                if (controller.isPlaying) {
                    val now = SystemClock.elapsedRealtime()
                    val posMs = controller.currentPosition.coerceAtLeast(0L)
                    val durMs = controller.duration
                    val posSec = (posMs / 1000L).toInt()
                    val fallbackDur = _playbackProgress.value.durationSeconds
                        .takeIf { it > 0 }
                        ?: _playbackState.value.durationSeconds
                    val durSec = if (durMs > 0L) (durMs / 1000L).toInt() else fallbackDur
                    val updatedProgress = PlaybackProgressState(
                        positionSeconds = posSec,
                        durationSeconds = durSec
                    )
                    if (_playbackProgress.value != updatedProgress) {
                        _playbackProgress.value = updatedProgress
                    }
                    if (!_playbackState.value.isPlaying) {
                        _playbackState.value = _playbackState.value.copy(
                            isPlaying = true,
                            isBuffering = false
                        )
                    }

                    val activeId = controller.currentMediaItem?.mediaId ?: _playbackState.value.currentTrackId
                    outgoingTrackPositionMs = posMs
                    if (durMs > 0L) {
                        outgoingTrackDurationMs = durMs
                    }
                    if (activeId != null) {
                        if (pendingListenTrackId != activeId) {
                            flushPendingListenTime(force = true)
                            pendingListenTrackId = activeId
                            pendingListenDuringFocus = isFocusAudioActive()
                        } else {
                            val deltaMs = if (lastPollElapsedMs > 0L) {
                                (now - lastPollElapsedMs).coerceIn(0L, 1_500L)
                            } else {
                                500L
                            }
                            pendingListenMs += deltaMs
                            pendingListenDuringFocus = pendingListenDuringFocus || isFocusAudioActive()
                            if (pendingListenMs >= 5_000L) {
                                flushPendingListenTime(force = false)
                            }
                        }
                    }
                    lastPollElapsedMs = now

                    if (activeId != null && YouTubeAudioSource.isYouTubeTrack(activeId)) {
                        preloadNextQueuedOnlineStream(controller)
                        val remainingAhead = (controller.mediaItemCount - 1 - controller.currentMediaItemIndex)
                            .coerceAtLeast(0)
                        if (_onlineState.value.autoplayEnabled &&
                            remainingAhead <= 1 &&
                            (durMs <= 0L || (durMs - posMs) <= 45_000L || posMs >= 3_000L)
                        ) {
                            maybeEnqueueAutoplayAhead(controller, activeId)
                        }
                    }
                } else {
                    lastPollElapsedMs = 0L
                }
            }
        }
    }

    private fun restoreFocusPreferences() {
        viewModelScope.launch {
            val saved = focusRepository.preferences.first()
            val todayKey = FocusPreferencesRepository.todayDateKey()
            val restored = FocusTimerState(
                selectedPreset = saved.selectedPreset,
                phase = TimerPhase.FOCUS,
                customFocusMinutes = saved.customFocusMinutes,
                customBreakMinutes = saved.customBreakMinutes,
                breakAudioMode = saved.breakAudioMode,
                playlistKey = saved.playlistKey,
                dailyFocusSeconds = saved.dailyFocusSeconds,
                todayFocusSeconds = saved.dailyFocusSeconds[todayKey] ?: 0
            )
            _focusTimerState.value = restored.copy(remainingSeconds = restored.currentPhaseTotalSeconds)
            _onlineState.value = _onlineState.value.copy(
                wifiOnly = saved.onlineWifiOnly,
                autoplayEnabled = saved.onlineAutoplay
            )
            _librarySort.value = saved.librarySort
            val controller = mediaController
            if (controller == null || (controller.mediaItemCount == 0 && !controller.isPlaying)) {
                _playbackState.value = _playbackState.value.copy(playbackSpeed = saved.playbackSpeed)
                if (controller != null && saved.playbackSpeed != SleepTimerEngine.DEFAULT_SPEED) {
                    controller.setPlaybackSpeed(saved.playbackSpeed)
                }
            }
        }
    }

    private fun startFocusTicker() {
        viewModelScope.launch {
            while (isActive) {
                delay(1_000L)
                val current = _focusTimerState.value
                if (current.isRunning) {
                    if (current.phase == TimerPhase.FOCUS) {
                        if (activeFocusSessionStartMs == null) {
                            activeFocusSessionStartMs = System.currentTimeMillis()
                        }
                        activeFocusSessionSeconds++
                    }
                    val todayKey = FocusPreferencesRepository.todayDateKey()
                    val result = FocusTimerEngine.tickOneSecondWithEvent(current, todayKey)
                    _focusTimerState.value = result.state
                    if (result.shouldPersistFocusSeconds) {
                        persistDailyFocusHistory(result.state.dailyFocusSeconds)
                    }
                    when (result.event) {
                        FocusTimerEvent.ENTERED_BREAK -> {
                            persistActiveFocusSessionIfNeeded(completed = true)
                            handleBreakAudio(result.state.breakAudioMode)
                        }
                        FocusTimerEvent.BREAK_FINISHED -> fadeVolumeTo(targetVolume = 1f, durationMs = 1_000L)
                        FocusTimerEvent.FOCUS_SECOND_LOGGED, null -> Unit
                    }
                }
            }
        }
    }

    private fun persistFocusSettings(state: FocusTimerState) {
        viewModelScope.launch {
            focusRepository.saveSettings(
                preset = state.selectedPreset,
                customFocusMinutes = state.customFocusMinutes,
                customBreakMinutes = state.customBreakMinutes,
                breakAudioMode = state.breakAudioMode,
                playlistKey = state.playlistKey
            )
        }
    }

    private fun persistDailyFocusHistory(history: Map<String, Int>) {
        viewModelScope.launch {
            focusRepository.saveDailyFocusHistory(history)
        }
    }

    private fun handleBreakAudio(mode: BreakAudioMode) {
        volumeFadeJob?.cancel()
        val controller = mediaController ?: return
        if (!controller.isPlaying && mode == BreakAudioMode.PAUSE) return

        volumeFadeJob = viewModelScope.launch {
            when (mode) {
                BreakAudioMode.PAUSE -> {
                    val startVol = controller.volume.coerceIn(0f, 1f)
                    val steps = 12
                    for (i in 1..steps) {
                        val fraction = i / steps.toFloat()
                        controller.volume = startVol * (1f - fraction)
                        delay(100L)
                    }
                    controller.pause()
                    controller.volume = 1f
                }

                BreakAudioMode.FADE -> {
                    val startVol = controller.volume.coerceIn(0f, 1f)
                    val targetVol = 0.15f
                    val steps = 18
                    for (i in 1..steps) {
                        val fraction = i / steps.toFloat()
                        controller.volume = startVol + (targetVol - startVol) * fraction
                        delay(120L)
                    }
                }
            }
        }
    }

    private fun fadeVolumeTo(targetVolume: Float, durationMs: Long) {
        volumeFadeJob?.cancel()
        val controller = mediaController ?: return
        val clampedTarget = targetVolume.coerceIn(0f, 1f)
        val startVol = controller.volume.coerceIn(0f, 1f)
        if (kotlin.math.abs(startVol - clampedTarget) < 0.01f) {
            controller.volume = clampedTarget
            return
        }
        volumeFadeJob = viewModelScope.launch {
            val steps = 10
            val stepDelay = (durationMs / steps).coerceAtLeast(30L)
            for (i in 1..steps) {
                val fraction = i / steps.toFloat()
                controller.volume = startVol + (clampedTarget - startVol) * fraction
                delay(stepDelay)
            }
            controller.volume = clampedTarget
        }
    }

    private fun startOrResumeFocusPlaylist() {
        val state = _focusTimerState.value
        val playback = _playbackState.value
        val playlistTracks = FocusTimerEngine.resolvePlaylistTracks(
            library = playback.library,
            calmQueueIds = playback.calmQueueIds,
            playlistKey = state.playlistKey
        ).filter { it.contentUri.isNotBlank() }

        if (playlistTracks.isEmpty()) {
            fadeVolumeTo(targetVolume = 1f, durationMs = 600L)
            return
        }

        val controller = mediaController
        val desiredIds = playlistTracks.map { it.id }
        val sameQueueLoaded = controller != null && playback.queueIds == desiredIds && controller.mediaItemCount > 0

        if (sameQueueLoaded && controller != null) {
            try {
                if (!controller.isPlaying) {
                    if (controller.playbackState == Player.STATE_ENDED) {
                        controller.seekToDefaultPosition(0)
                    }
                    controller.play()
                }
                fadeVolumeTo(targetVolume = 1f, durationMs = 800L)
            } catch (e: Exception) {
                Log.e("ShurViewModel", "Failed to resume focus playlist", e)
                _playbackErrors.tryEmit(e.localizedMessage ?: "Could not play this audio file")
            }
        } else {
            volumeFadeJob?.cancel()
            controller?.volume = 1f
            playTrack(playlistTracks.first().id, queueOverride = playlistTracks)
        }
    }

    private fun startClockWatcher() {
        viewModelScope.launch {
            while (isActive) {
                delay(60_000L)
                _currentHour.value = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
            }
        }
    }

    private fun syncFromController() {
        val controller = mediaController ?: return
        val currentMediaId = controller.currentMediaItem?.mediaId
        val currentState = _playbackState.value

        val recoveredMap = currentState.recoveredTracksById.toMutableMap()
        val onlineMap = currentState.onlineTracksById.toMutableMap()
        val activeQueueIds = buildList {
            for (i in 0 until controller.mediaItemCount) {
                val item = controller.getMediaItemAt(i)
                val itemId = item.mediaId
                if (itemId.isNotBlank()) {
                    add(itemId)
                    val inLibrary = currentState.library.any { it.id == itemId }
                    if (!inLibrary && itemId !in recoveredMap) {
                        item.toRecoveredTrackOrNull()?.let { recovered ->
                            recoveredMap[itemId] = recovered
                            if (YouTubeAudioSource.isYouTubeTrack(itemId) && itemId !in onlineMap) {
                                onlineMap[itemId] = recovered
                            }
                        }
                    }
                }
            }
        }

        val posSec = (controller.currentPosition.coerceAtLeast(0L) / 1000L).toInt()
        val durMs = controller.duration
        val fallbackDur = currentState.library.firstOrNull { it.id == currentMediaId }?.durationSeconds
            ?: onlineMap[currentMediaId]?.durationSeconds
            ?: recoveredMap[currentMediaId]?.durationSeconds
            ?: 0
        val durSec = if (durMs > 0L) (durMs / 1000L).toInt() else fallbackDur
        val repeat = when (controller.repeatMode) {
            Player.REPEAT_MODE_ONE -> RepeatMode.ONE
            Player.REPEAT_MODE_ALL -> RepeatMode.ALL
            else -> RepeatMode.OFF
        }

        val resolvedCurrentId = currentMediaId
            ?: if (controller.mediaItemCount == 0) currentState.currentTrackId else null
        val controllerSpeed = SleepTimerEngine.clampSpeed(controller.playbackParameters.speed)
        val controllerSleep = PlaybackServiceContract.fromBundle(controller.sessionExtras)
        val isBufferingNow = controller.playbackState == Player.STATE_BUFFERING

        _playbackProgress.value = PlaybackProgressState(
            positionSeconds = posSec,
            durationSeconds = durSec
        )
        _playbackState.value = currentState.copy(
            currentTrackId = resolvedCurrentId,
            isPlaying = controller.isPlaying,
            isBuffering = isBufferingNow,
            positionSeconds = posSec,
            durationSeconds = durSec,
            shuffleEnabled = controller.shuffleModeEnabled,
            repeatMode = repeat,
            queueIds = activeQueueIds,
            onlineTracksById = onlineMap,
            recoveredTracksById = recoveredMap,
            playbackSpeed = controllerSpeed,
            sleepTimer = controllerSleep
        )
    }

    private fun updateSleepTimerFromExtras(extras: Bundle?) {
        val parsed = PlaybackServiceContract.fromBundle(extras)
        if (_playbackState.value.sleepTimer != parsed) {
            _playbackState.value = _playbackState.value.copy(sleepTimer = parsed)
        }
    }

    // Audio Permission & MediaStore Scanning
    fun hasAudioPermission(): Boolean =
        ContextCompat.checkSelfPermission(
            getApplication(),
            requiredAudioPermission()
        ) == PackageManager.PERMISSION_GRANTED

    fun checkAndScanLibrary() {
        if (hasAudioPermission()) {
            scanLibrary()
        } else {
            val currentLoad = _playbackState.value.loadState
            val nextLoad = if (currentLoad == LibraryLoadState.PERMISSION_DENIED) {
                LibraryLoadState.PERMISSION_DENIED
            } else {
                LibraryLoadState.PERMISSION_REQUIRED
            }
            _playbackState.value = _playbackState.value.copy(loadState = nextLoad)
            _identifyState.value = _identifyState.value.copy(status = IdentifyStatus.EMPTY_LIBRARY)
        }
    }

    fun onAudioPermissionResult(granted: Boolean) {
        if (granted) {
            scanLibrary()
        } else {
            _playbackState.value = _playbackState.value.copy(
                loadState = LibraryLoadState.PERMISSION_DENIED,
                library = emptyList()
            )
            _identifyState.value = _identifyState.value.copy(
                status = IdentifyStatus.EMPTY_LIBRARY,
                matchedTrack = null
            )
        }
    }

    fun scanLibrary() {
        if (!hasAudioPermission()) {
            _playbackState.value = _playbackState.value.copy(loadState = LibraryLoadState.PERMISSION_REQUIRED)
            return
        }
        if (scanJob?.isActive == true) return
        scanJob = viewModelScope.launch {
            _playbackState.value = _playbackState.value.copy(loadState = LibraryLoadState.LOADING)
            val tracks = mediaStoreRepository.queryLocalTracks()
            val prepared = withContext(Dispatchers.Default) {
                val indexed = tracks.associateBy { it.id }
                val validIds = indexed.keys
                val filteredCalmIds = _playbackState.value.calmQueueIds.filter { it in validIds }
                Triple(indexed, validIds, filteredCalmIds)
            }
            val indexed = prepared.first
            val validIds = prepared.second
            val filteredCalmIds = prepared.third
            libraryTrackById = indexed

            val current = _playbackState.value
            val activeControllerId = mediaController?.currentMediaItem?.mediaId
            val safeCurrentId = current.currentTrackId?.takeIf { id ->
                id in validIds ||
                    YouTubeAudioSource.isYouTubeTrack(id) ||
                    id in current.onlineTracksById ||
                    id in current.recoveredTracksById ||
                    id == activeControllerId
            } ?: activeControllerId

            _playbackState.value = current.copy(
                loadState = LibraryLoadState.LOADED,
                library = tracks,
                currentTrackId = safeCurrentId,
                calmQueueIds = filteredCalmIds
            )
            if (filteredCalmIds.size != current.calmQueueIds.size) {
                themeRepository.saveCalmQueueIds(filteredCalmIds)
            }

            if (tracks.isEmpty()) {
                analysisJob?.cancel()
                _analysisProgress.value = LibraryAnalysisProgress()
                _identifyState.value = _identifyState.value.copy(
                    status = IdentifyStatus.EMPTY_LIBRARY,
                    matchedTrack = null,
                    totalTrackCount = 0,
                    indexedTrackCount = 0,
                    isIndexing = false
                )
            } else {
                if (_identifyState.value.status == IdentifyStatus.EMPTY_LIBRARY) {
                    _identifyState.value = _identifyState.value.copy(
                        status = IdentifyStatus.IDLE,
                        totalTrackCount = tracks.size
                    )
                } else {
                    _identifyState.value = _identifyState.value.copy(totalTrackCount = tracks.size)
                }
                startBackgroundAudioAnalysis(tracks)
            }
        }
    }

    /**
     * Analyses and fingerprints every uncached local track on a background thread, saving both
     * tempo/energy and spectrogram peak-pair hashes in Room.
     * Unchanged files that already have the current fingerprint version are skipped.
     */
    private fun startBackgroundAudioAnalysis(tracks: List<Track>) {
        analysisJob?.cancel()
        analysisJob = viewModelScope.launch(Dispatchers.IO) {
            val validIds = tracks.map { it.id }.toSet()
            analysisRepository.pruneDeletedTracks(validIds)
            val cached = analysisRepository.getCachedEntitiesById()

            var doneCount = tracks.count { track ->
                cached[track.id]?.isUpToDate(track) == true
            }
            val pending = tracks.filter { track ->
                cached[track.id]?.isUpToDate(track) != true && track.contentUri.isNotBlank()
            }

            _analysisProgress.value = LibraryAnalysisProgress(
                analyzedCount = doneCount,
                totalCount = tracks.size,
                isRunning = pending.isNotEmpty()
            )
            _identifyState.value = _identifyState.value.copy(
                totalTrackCount = tracks.size,
                isIndexing = pending.isNotEmpty()
            )

            for (track in pending) {
                if (!isActive) break
                val result = audioAnalyzer.analyzeAndFingerprint(
                    trackId = track.id,
                    contentUri = track.contentUri,
                    durationSeconds = track.durationSeconds
                )
                if (result != null) {
                    analysisRepository.saveAnalysisAndFingerprints(
                        track = track,
                        features = result.features,
                        fingerprints = result.fingerprints
                    )
                }
                doneCount++
                _analysisProgress.value = LibraryAnalysisProgress(
                    analyzedCount = doneCount.coerceAtMost(tracks.size),
                    totalCount = tracks.size,
                    isRunning = true
                )
                // Small breather keeps UI scrolling and audio playback completely smooth.
                delay(40L)
            }

            _analysisProgress.value = LibraryAnalysisProgress(
                analyzedCount = doneCount.coerceAtMost(tracks.size),
                totalCount = tracks.size,
                isRunning = false
            )
            _identifyState.value = _identifyState.value.copy(
                totalTrackCount = tracks.size,
                isIndexing = false
            )
        }
    }

    // Library actions
    fun updateSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun selectLibraryTab(tab: LibraryTab) {
        _libraryTab.value = tab
    }

    private fun allowActionTap(actionKey: String, cooldownMs: Long = 320L): Boolean {
        val now = SystemClock.elapsedRealtime()
        val prev = lastTapMsByAction[actionKey] ?: 0L
        if (now - prev < cooldownMs) return false
        lastTapMsByAction[actionKey] = now
        return true
    }

    // Player actions powered by Media3 MediaController
    fun playTrack(
        trackId: String,
        queueOverride: List<Track>? = null,
        keepMixedQueue: Boolean = false
    ) {
        if (!keepMixedQueue && !allowActionTap("play_track:$trackId", 260L)) return
        if (!keepMixedQueue) {
            mixedPlaybackQueue = emptyList()
            mixedPlaybackIndex = -1
        }
        val sourceTracks = queueOverride ?: _playbackState.value.library
        queueLoadJob?.cancel()
        queueLoadJob = viewModelScope.launch {
            val built = withContext(Dispatchers.Default) {
                val paired = sourceTracks
                    .asSequence()
                    .filter { it.contentUri.isNotBlank() }
                    .mapNotNull { track -> track.toMediaItemOrNull()?.let { track to it } }
                    .toList()
                val startIndex = paired.indexOfFirst { it.first.id == trackId }
                if (paired.isEmpty() || startIndex < 0) null
                else Triple(paired.map { it.first }, paired.map { it.second }, startIndex)
            }
            if (built == null) {
                _playbackErrors.tryEmit("Could not play this audio file")
                return@launch
            }

            val queueTracks = built.first
            val mediaItems = built.second
            val startIndex = built.third
            val controller = mediaController
            if (controller != null) {
                try {
                    controller.setMediaItems(mediaItems, startIndex, 0L)
                    controller.prepare()
                    controller.play()
                } catch (e: Exception) {
                    Log.e("ShurViewModel", "Failed to play track $trackId", e)
                    val title = queueTracks[startIndex].title
                    _playbackErrors.tryEmit("Could not play \"$title\"")
                    return@launch
                }
            }

            val updated = PlayerEngine.playTrack(
                _playbackState.value.copy(queueIds = queueTracks.map { it.id }),
                trackId
            )
            _playbackState.value = updated
            _playbackProgress.value = PlaybackProgressState(
                positionSeconds = 0,
                durationSeconds = updated.activeDurationSeconds
            )
        }
    }

    fun playCalmQueue(startTrackId: String? = null) {
        val calmTracks = _playbackState.value.calmQueueTracks
        if (calmTracks.isEmpty()) return
        val targetId = startTrackId ?: calmTracks.first().id
        playTrack(trackId = targetId, queueOverride = calmTracks)
    }

    /**
     * Plays similar tracks for both local songs (via cached tempo & energy distance) and
     * online YouTube songs (via NewPipeExtractor related items). Shows a clear message if none are found.
     */
    fun playSimilar(trackId: String) {
        if (_playbackState.value.isLoadingSimilar) return
        if (!allowActionTap("play_similar", 400L)) return

        if (YouTubeAudioSource.isYouTubeTrack(trackId)) {
            val seed = resolveOnlineTrack(trackId)
            if (seed == null) {
                _playbackErrors.tryEmit("Could not find song details to load similar tracks.")
                return
            }
            val app = getApplication<Application>()
            val wifiOnly = _onlineState.value.wifiOnly
            similarJob?.cancel()
            onlinePlayJob?.cancel()
            similarJob = viewModelScope.launch {
                _playbackState.value = _playbackState.value.copy(isLoadingSimilar = true)
                _onlineState.value = _onlineState.value.copy(
                    loadingTrackId = seed.id,
                    errorMessage = null
                )
                try {
                    when (val outcome = YouTubeAudioSource.getRelatedSongs(app, seed, wifiOnly)) {
                        is YouTubeAudioSource.Outcome.Failure -> {
                            _onlineState.value = _onlineState.value.copy(
                                loadingTrackId = null,
                                errorMessage = outcome.message
                            )
                            _playbackErrors.tryEmit(outcome.message)
                        }

                        is YouTubeAudioSource.Outcome.Success -> {
                            val related = outcome.value.filter { it.id != seed.id }
                            if (related.isEmpty()) {
                                val msg = "No similar songs found for \"${seed.title}\"."
                                _onlineState.value = _onlineState.value.copy(
                                    loadingTrackId = null,
                                    errorMessage = msg
                                )
                                _playbackErrors.tryEmit(msg)
                                return@launch
                            }
                            _playbackMessages.tryEmit("Playing similar tracks")
                            playOnlineTrack(related.first(), queueOverride = related)
                        }
                    }
                } finally {
                    _playbackState.value = _playbackState.value.copy(isLoadingSimilar = false)
                }
            }
            return
        }

        val library = _playbackState.value.library
        val seed = libraryTrackById[trackId] ?: library.firstOrNull { it.id == trackId }
        if (seed == null) {
            _playbackErrors.tryEmit("Could not find this song in your library.")
            return
        }
        similarJob?.cancel()
        similarJob = viewModelScope.launch {
            _playbackState.value = _playbackState.value.copy(isLoadingSimilar = true)
            try {
                val featuresSnapshot = audioFeatures.value
                val queue = withContext(Dispatchers.Default) {
                    AudioMoodEngine.buildSimilarQueue(
                        seedTrack = seed,
                        allTracks = library,
                        featuresById = featuresSnapshot
                    )
                }
                if (queue.size <= 1) {
                    _playbackErrors.tryEmit("No other local songs found to play similar.")
                    return@launch
                }
                _playbackMessages.tryEmit("Playing similar tracks")
                playTrack(trackId = queue.first().id, queueOverride = queue)
            } finally {
                _playbackState.value = _playbackState.value.copy(isLoadingSimilar = false)
            }
        }
    }

    /**
     * Picks the calmest songs based on analysed energy & tempo, saves them as the
     * Calm queue, and optionally starts playing right away.
     */
    fun buildAndPlayAutoCalmQueue(startPlayback: Boolean = true) {
        if (calmBuildJob?.isActive == true) return
        val library = _playbackState.value.library
        if (library.isEmpty()) return
        calmBuildJob = viewModelScope.launch {
            val featuresSnapshot = audioFeatures.value
            val calmTracks = withContext(Dispatchers.Default) {
                AudioMoodEngine.buildCalmQueue(
                    allTracks = library,
                    featuresById = featuresSnapshot
                )
            }
            if (calmTracks.isEmpty()) return@launch
            val calmIds = calmTracks.map { it.id }
            _playbackState.value = _playbackState.value.copy(calmQueueIds = calmIds)
            themeRepository.saveCalmQueueIds(calmIds)
            if (startPlayback) {
                playTrack(trackId = calmTracks.first().id, queueOverride = calmTracks)
            }
        }
    }

    fun togglePlayPause() {
        val controller = mediaController
        if (controller != null) {
            try {
                if (controller.mediaItemCount == 0 && _playbackState.value.library.isNotEmpty()) {
                    playTrack(_playbackState.value.currentTrackId ?: _playbackState.value.library.first().id)
                    return
                }
                if (controller.isPlaying) {
                    controller.pause()
                } else {
                    if (controller.playbackState == Player.STATE_ENDED) {
                        controller.seekToDefaultPosition(0)
                    }
                    controller.play()
                }
            } catch (e: Exception) {
                Log.e("ShurViewModel", "Failed to toggle playback", e)
                _playbackErrors.tryEmit("Could not play this audio file")
            }
        } else {
            _playbackState.value = PlayerEngine.togglePlayPause(_playbackState.value)
        }
    }

    fun nextTrack() {
        if (mixedPlaybackQueue.isNotEmpty()) {
            advanceMixedQueue(delta = 1)
            return
        }
        val controller = mediaController
        if (controller != null && controller.mediaItemCount > 0) {
            try {
                if (controller.hasNextMediaItem()) {
                    controller.seekToNextMediaItem()
                    controller.play()
                    return
                }
                val currentId = _playbackState.value.currentTrackId
                val onlineQueue = _onlineState.value.queue
                if (YouTubeAudioSource.isYouTubeTrack(currentId)) {
                    if (onlineQueue.isNotEmpty()) {
                        val idx = onlineQueue.indexOfFirst { it.id == currentId }
                        val nextInQueue = if (idx in 0 until onlineQueue.lastIndex) onlineQueue[idx + 1] else null
                        if (nextInQueue != null) {
                            playOnlineTrack(nextInQueue, queueOverride = onlineQueue)
                            return
                        }
                    }
                    if (_onlineState.value.autoplayEnabled && currentId != null) {
                        resolveOnlineTrack(currentId)?.let { track ->
                            scheduleOnlineAutoplay(track, playImmediatelyIfEnded = true)
                            return
                        }
                    }
                }
                controller.seekTo(0, 0L)
                controller.play()
            } catch (e: Exception) {
                Log.e("ShurViewModel", "Failed to skip to next track", e)
                _playbackErrors.tryEmit("Could not play this audio file")
            }
        } else {
            val outgoingId = _playbackState.value.currentTrackId
            if (outgoingId != null) {
                recordSkipEvent(outgoingId, duringFocus = isFocusAudioActive())
            }
            val nextState = PlayerEngine.next(_playbackState.value)
            _playbackState.value = nextState
            nextState.currentTrackId?.let { recordPlayEvent(it) }
        }
    }

    fun previousTrack() {
        val currentPos = _playbackProgress.value.positionSeconds
        if (mixedPlaybackQueue.isNotEmpty()) {
            if (currentPos > 4) {
                seekToFraction(0f)
            } else {
                advanceMixedQueue(delta = -1)
            }
            return
        }
        val controller = mediaController
        if (controller != null && controller.mediaItemCount > 0) {
            try {
                controller.seekToPrevious()
                controller.play()
            } catch (e: Exception) {
                Log.e("ShurViewModel", "Failed to skip to previous track", e)
                _playbackErrors.tryEmit("Could not play this audio file")
            }
        } else {
            val prevId = _playbackState.value.currentTrackId
            val prevPos = _playbackState.value.positionSeconds
            val prevState = PlayerEngine.previous(_playbackState.value)
            _playbackState.value = prevState
            if (prevId != null && prevPos <= 4 && prevState.currentTrackId != prevId) {
                recordSkipEvent(prevId, duringFocus = isFocusAudioActive())
                prevState.currentTrackId?.let { recordPlayEvent(it) }
            }
        }
    }

    fun seekToFraction(fraction: Float) {
        val safeFraction = fraction.coerceIn(0f, 1f)
        val controller = mediaController
        if (controller != null && controller.duration > 0L) {
            try {
                controller.seekTo((controller.duration * safeFraction).toLong())
            } catch (e: Exception) {
                Log.e("ShurViewModel", "Failed to seek track", e)
            }
        }
        val dur = _playbackProgress.value.durationSeconds
            .takeIf { it > 0 }
            ?: _playbackState.value.activeDurationSeconds
        val targetSec = (dur * safeFraction).toInt()
        _playbackProgress.value = PlaybackProgressState(
            positionSeconds = targetSec,
            durationSeconds = dur
        )
        _playbackState.value = PlayerEngine.seekToFraction(_playbackState.value, safeFraction)
    }

    fun currentPlaybackPositionMs(): Long {
        val controller = mediaController
        val expectedId = _playbackState.value.currentTrackId
        if (controller != null) {
            return try {
                val activeMediaId = controller.currentMediaItem?.mediaId
                if (expectedId != null && activeMediaId != null && activeMediaId != expectedId) {
                    0L
                } else {
                    controller.currentPosition.coerceAtLeast(0L)
                }
            } catch (_: Exception) {
                _playbackProgress.value.positionSeconds * 1_000L
            }
        }
        return _playbackProgress.value.positionSeconds * 1_000L
    }

    fun seekToMs(positionMs: Long) {
        val durSec = _playbackProgress.value.durationSeconds
            .takeIf { it > 0 }
            ?: _playbackState.value.activeDurationSeconds
        val maxMs = if (durSec > 0) durSec * 1_000L else Long.MAX_VALUE
        val targetMs = positionMs.coerceIn(0L, maxMs)
        val controller = mediaController
        if (controller != null) {
            try {
                val controllerDur = controller.duration
                val safeTarget = if (controllerDur > 0L) targetMs.coerceIn(0L, controllerDur) else targetMs
                controller.seekTo(safeTarget)
            } catch (e: Exception) {
                Log.e("ShurViewModel", "Failed to seek track to ${targetMs}ms", e)
            }
        }
        val targetSec = (targetMs / 1_000L).toInt()
        _playbackProgress.value = PlaybackProgressState(
            positionSeconds = targetSec,
            durationSeconds = durSec
        )
        if (durSec > 0) {
            _playbackState.value = PlayerEngine.seekToFraction(
                _playbackState.value,
                (targetMs.toFloat() / (durSec * 1_000f)).coerceIn(0f, 1f)
            )
        }
    }

    fun loadLyricsForCurrentTrack(forceRefresh: Boolean = false) {
        val track = _playbackState.value.currentTrack
        if (track == null) {
            lyricsLoadJob?.cancel()
            _lyricsState.value = LyricsUiState()
            return
        }
        val current = _lyricsState.value
        if (!forceRefresh && current.trackId == track.id &&
            (current.status == LyricsLoadStatus.LOADED || current.status == LyricsLoadStatus.LOADING)
        ) {
            return
        }

        val cleaned = LyricsEngine.cleanYouTubeTitle(track.title, track.artist)
        lyricsLoadJob?.cancel()
        lyricsSearchJob?.cancel()

        _lyricsState.value = LyricsUiState(
            trackId = track.id,
            status = LyricsLoadStatus.LOADING,
            cleanedQuery = cleaned.searchQuery,
            manualQuery = cleaned.searchQuery
        )

        lyricsLoadJob = viewModelScope.launch {
            // 1. Check offline Room cache first so lyrics and timing offset load instantly without internet.
            val cached = analysisRepository.getCachedLyrics(track.id)
            if (cached != null && !forceRefresh) {
                val synced = cached.syncedLyrics?.let { LyricsEngine.parseLrc(it) }.orEmpty()
                if (synced.isNotEmpty() || !cached.plainLyrics.isNullOrBlank() || cached.isInstrumental) {
                    _lyricsState.value = _lyricsState.value.copy(
                        status = LyricsLoadStatus.LOADED,
                        matchedTitle = cached.matchedTitle.ifBlank { track.title },
                        matchedArtist = cached.matchedArtist.ifBlank { track.artist },
                        albumName = cached.albumName,
                        syncedLines = synced,
                        plainLyrics = cached.plainLyrics,
                        isInstrumental = cached.isInstrumental,
                        isFromCache = true,
                        offsetMs = cached.offsetMs,
                        errorMessage = null
                    )
                    return@launch
                }
            }

            // 2. Fetch from public LRCLIB API on IO dispatcher.
            try {
                val best = LrclibApiClient.findBestLyrics(
                    cleaned = cleaned,
                    albumName = track.album,
                    durationSeconds = track.durationSeconds
                )
                if (_playbackState.value.currentTrackId != track.id) return@launch
                if (best == null) {
                    _lyricsState.value = _lyricsState.value.copy(
                        status = LyricsLoadStatus.NOT_FOUND,
                        errorMessage = null
                    )
                    return@launch
                }

                val preservedOffset = cached?.offsetMs ?: best.syncedLyrics
                    ?.let { LyricsEngine.parseLrcOffsetMs(it) } ?: 0L
                val toCache = CachedLyrics(
                    trackId = track.id,
                    lrclibId = best.lrclibId,
                    matchedTitle = best.trackName,
                    matchedArtist = best.artistName,
                    albumName = best.albumName,
                    syncedLyrics = best.syncedLyrics,
                    plainLyrics = best.plainLyrics,
                    isInstrumental = best.isInstrumental,
                    offsetMs = preservedOffset,
                    updatedAtMs = System.currentTimeMillis()
                )
                analysisRepository.saveCachedLyrics(toCache)

                val synced = best.syncedLyrics?.let { LyricsEngine.parseLrc(it) }.orEmpty()
                _lyricsState.value = _lyricsState.value.copy(
                    status = LyricsLoadStatus.LOADED,
                    matchedTitle = best.trackName,
                    matchedArtist = best.artistName,
                    albumName = best.albumName,
                    syncedLines = synced,
                    plainLyrics = best.plainLyrics,
                    isInstrumental = best.isInstrumental,
                    isFromCache = false,
                    offsetMs = preservedOffset,
                    errorMessage = null
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w("ShurViewModel", "LRCLIB lyrics fetch failed for '${track.title}'", e)
                if (_playbackState.value.currentTrackId != track.id) return@launch
                _lyricsState.value = _lyricsState.value.copy(
                    status = LyricsLoadStatus.ERROR,
                    errorMessage = e.message
                )
            }
        }
    }

    fun updateManualLyricsQuery(query: String) {
        _lyricsState.value = _lyricsState.value.copy(manualQuery = query)
    }

    fun searchLyricsManually(query: String = _lyricsState.value.manualQuery) {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return
        lyricsSearchJob?.cancel()
        _lyricsState.value = _lyricsState.value.copy(
            manualQuery = trimmed,
            isSearchingManual = true,
            manualSearchError = null,
            hasSearchedManually = true
        )
        lyricsSearchJob = viewModelScope.launch {
            try {
                val results = LrclibApiClient.search(trimmed)
                val sorted = results.sortedWith(
                    compareByDescending<LyricsCandidate> { it.hasSynced }
                        .thenByDescending { it.hasPlain }
                )
                _lyricsState.value = _lyricsState.value.copy(
                    isSearchingManual = false,
                    searchResults = sorted,
                    manualSearchError = null
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w("ShurViewModel", "Manual LRCLIB search failed for '$trimmed'", e)
                _lyricsState.value = _lyricsState.value.copy(
                    isSearchingManual = false,
                    manualSearchError = "Could not search LRCLIB. Check your connection and try again."
                )
            }
        }
    }

    fun selectLyricsCandidate(candidate: LyricsCandidate) {
        val track = _playbackState.value.currentTrack ?: return
        val inlineOffset = candidate.syncedLyrics?.let { LyricsEngine.parseLrcOffsetMs(it) } ?: 0L
        val synced = candidate.syncedLyrics?.let { LyricsEngine.parseLrc(it) }.orEmpty()

        _lyricsState.value = _lyricsState.value.copy(
            trackId = track.id,
            status = LyricsLoadStatus.LOADED,
            matchedTitle = candidate.trackName,
            matchedArtist = candidate.artistName,
            albumName = candidate.albumName,
            syncedLines = synced,
            plainLyrics = candidate.plainLyrics,
            isInstrumental = candidate.isInstrumental,
            isFromCache = false,
            offsetMs = inlineOffset,
            errorMessage = null
        )

        viewModelScope.launch {
            analysisRepository.saveCachedLyrics(
                CachedLyrics(
                    trackId = track.id,
                    lrclibId = candidate.lrclibId,
                    matchedTitle = candidate.trackName,
                    matchedArtist = candidate.artistName,
                    albumName = candidate.albumName,
                    syncedLyrics = candidate.syncedLyrics,
                    plainLyrics = candidate.plainLyrics,
                    isInstrumental = candidate.isInstrumental,
                    offsetMs = inlineOffset,
                    updatedAtMs = System.currentTimeMillis()
                )
            )
        }
    }

    fun adjustLyricsOffset(deltaMs: Long) {
        val current = _lyricsState.value
        val trackId = current.trackId ?: return
        val updated = LyricsEngine.clampOffsetMs(current.offsetMs + deltaMs)
        if (updated == current.offsetMs) return
        _lyricsState.value = current.copy(offsetMs = updated)
        viewModelScope.launch {
            analysisRepository.updateLyricsOffset(trackId, updated)
        }
    }

    fun resetLyricsOffset() {
        val current = _lyricsState.value
        val trackId = current.trackId ?: return
        if (current.offsetMs == 0L) return
        _lyricsState.value = current.copy(offsetMs = 0L)
        viewModelScope.launch {
            analysisRepository.updateLyricsOffset(trackId, 0L)
        }
    }

    fun shuffleAll() {
        if (!allowActionTap("shuffle_all", 350L)) return
        mixedPlaybackQueue = emptyList()
        mixedPlaybackIndex = -1
        val library = _playbackState.value.library
        queueLoadJob?.cancel()
        queueLoadJob = viewModelScope.launch {
            val paired = withContext(Dispatchers.Default) {
                library
                    .asSequence()
                    .filter { it.contentUri.isNotBlank() }
                    .mapNotNull { track -> track.toMediaItemOrNull()?.let { track to it } }
                    .toList()
            }
            if (paired.isEmpty()) {
                _playbackErrors.tryEmit("Could not play this audio file")
                return@launch
            }
            val tracks = paired.map { it.first }
            val mediaItems = paired.map { it.second }
            val startIndex = Random.nextInt(tracks.size)
            val controller = mediaController
            if (controller != null) {
                try {
                    controller.shuffleModeEnabled = true
                    controller.setMediaItems(mediaItems, startIndex, 0L)
                    controller.prepare()
                    controller.play()
                } catch (e: Exception) {
                    Log.e("ShurViewModel", "Failed to shuffle library", e)
                    _playbackErrors.tryEmit("Could not play \"${tracks[startIndex].title}\"")
                    return@launch
                }
            }
            _playbackProgress.value = PlaybackProgressState(
                positionSeconds = 0,
                durationSeconds = tracks[startIndex].durationSeconds
            )
            _playbackState.value = _playbackState.value.copy(
                shuffleEnabled = true,
                currentTrackId = tracks[startIndex].id,
                positionSeconds = 0,
                durationSeconds = tracks[startIndex].durationSeconds,
                isPlaying = true,
                queueIds = tracks.map { it.id }
            )
        }
    }

    fun toggleShuffle() {
        val controller = mediaController
        if (controller != null) {
            controller.shuffleModeEnabled = !controller.shuffleModeEnabled
        } else {
            _playbackState.value = PlayerEngine.toggleShuffle(_playbackState.value)
        }
    }

    fun cycleRepeat() {
        val controller = mediaController
        if (controller != null) {
            controller.repeatMode = when (controller.repeatMode) {
                Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ALL
                Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE
                else -> Player.REPEAT_MODE_OFF
            }
        } else {
            _playbackState.value = PlayerEngine.cycleRepeat(_playbackState.value)
        }
    }

    fun setPlaybackSpeed(speed: Float) {
        val clamped = SleepTimerEngine.clampSpeed(speed)
        _playbackState.value = _playbackState.value.copy(playbackSpeed = clamped)
        mediaController?.setPlaybackSpeed(clamped)
        viewModelScope.launch {
            focusRepository.savePlaybackSpeed(clamped)
        }
    }

    fun startSleepTimerMinutes(minutes: Int) {
        val clamped = SleepTimerEngine.clampSleepMinutes(minutes)
        val args = Bundle().apply { putInt(PlaybackServiceContract.EXTRA_MINUTES, clamped) }
        sendSleepCommand(PlaybackServiceContract.CMD_START_MINUTES, args)
        _playbackMessages.tryEmit("Sleep timer set for $clamped min")
    }

    fun startSleepTimerEndOfSong() {
        val controller = mediaController
        if (controller == null || controller.mediaItemCount == 0) {
            _playbackErrors.tryEmit("Play a song first to stop at the end of the track.")
            return
        }
        sendSleepCommand(PlaybackServiceContract.CMD_START_END_OF_SONG, Bundle.EMPTY)
        _playbackMessages.tryEmit("Sleep timer set for end of song")
    }

    fun cancelSleepTimer() {
        sendSleepCommand(PlaybackServiceContract.CMD_CANCEL, Bundle.EMPTY)
        _playbackState.value = _playbackState.value.copy(sleepTimer = SleepTimerState())
        _playbackMessages.tryEmit("Sleep timer cancelled")
    }

    private fun sendSleepCommand(command: SessionCommand, args: Bundle) {
        val controller = mediaController
        if (controller == null || !controller.isConnected) {
            pendingSleepCommand = command to args
            ensureMediaControllerConnected()
            return
        }
        val app = getApplication<Application>()
        val resultFuture = controller.sendCustomCommand(command, args)
        resultFuture.addListener(
            {
                try {
                    val result = resultFuture.get()
                    updateSleepTimerFromExtras(result.extras)
                } catch (e: Exception) {
                    Log.w("ShurViewModel", "Failed sleep timer command ${command.customAction}", e)
                }
            },
            ContextCompat.getMainExecutor(app)
        )
    }

    fun toggleCalmQueue(trackId: String) {
        val updated = PlayerEngine.toggleCalmQueue(_playbackState.value, trackId)
        _playbackState.value = updated
        viewModelScope.launch {
            themeRepository.saveCalmQueueIds(updated.calmQueueIds)
        }
    }

    fun addToCalmQueue(trackId: String) {
        val updated = PlayerEngine.addToCalmQueue(_playbackState.value, trackId)
        _playbackState.value = updated
        viewModelScope.launch {
            themeRepository.saveCalmQueueIds(updated.calmQueueIds)
        }
    }

    fun removeFromCalmQueue(trackId: String) {
        val updated = PlayerEngine.removeFromCalmQueue(_playbackState.value, trackId)
        _playbackState.value = updated
        viewModelScope.launch {
            themeRepository.saveCalmQueueIds(updated.calmQueueIds)
        }
    }

    // Library Sorting (persisted locally via DataStore)
    fun setLibrarySortOption(option: LibrarySortOption) {
        val current = _librarySort.value
        val updated = if (current.option == option) {
            current.copy(ascending = !current.ascending)
        } else {
            LibrarySortConfig(option = option, ascending = option.defaultAscending)
        }
        _librarySort.value = updated
        viewModelScope.launch {
            focusRepository.saveLibrarySort(updated)
        }
    }

    fun setLibrarySortDirection(ascending: Boolean) {
        val updated = _librarySort.value.copy(ascending = ascending)
        _librarySort.value = updated
        viewModelScope.launch {
            focusRepository.saveLibrarySort(updated)
        }
    }

    // Favorites & Playlists (persisted locally in Room; supports both local & YouTube tracks)
    fun toggleFavorite(track: Track) {
        viewModelScope.launch {
            val added = playlistRepository.toggleFavorite(track)
            if (YouTubeAudioSource.isYouTubeTrack(track.id)) {
                _playbackState.value = _playbackState.value.copy(
                    onlineTracksById = _playbackState.value.onlineTracksById + (track.id to track)
                )
            }
            _playbackMessages.tryEmit(if (added) "Added to Favorites" else "Removed from Favorites")
        }
    }

    fun toggleFavoriteById(trackId: String) {
        val track = _playbackState.value.currentTrack?.takeIf { it.id == trackId }
            ?: libraryTrackById[trackId]
            ?: _playbackState.value.onlineTracksById[trackId]
            ?: _playbackState.value.recoveredTracksById[trackId]
            ?: savedTracks.value.firstOrNull { it.id == trackId }
            ?: return
        toggleFavorite(track)
    }

    fun createPlaylist(name: String, onCreated: ((String) -> Unit)? = null) {
        val clean = PlaylistEngine.normalizeName(name)
        if (clean.isEmpty()) {
            _playbackErrors.tryEmit("Enter a playlist name.")
            return
        }
        viewModelScope.launch {
            val id = playlistRepository.createPlaylist(clean)
            if (id != null) {
                _playbackMessages.tryEmit("Created playlist \"$clean\"")
                onCreated?.invoke(id)
            }
        }
    }

    fun renamePlaylist(playlistId: String, newName: String) {
        val clean = PlaylistEngine.normalizeName(newName)
        if (clean.isEmpty()) {
            _playbackErrors.tryEmit("Enter a playlist name.")
            return
        }
        viewModelScope.launch {
            val renamed = playlistRepository.renamePlaylist(playlistId, clean)
            if (renamed) {
                _playbackMessages.tryEmit("Renamed to \"$clean\"")
            }
        }
    }

    fun deletePlaylist(playlistId: String) {
        viewModelScope.launch {
            playlistRepository.deletePlaylist(playlistId)
            _playbackMessages.tryEmit("Playlist deleted")
        }
    }

    fun addTrackToPlaylist(playlistId: String, track: Track) {
        viewModelScope.launch {
            val added = playlistRepository.addTrackToPlaylist(playlistId, track)
            if (YouTubeAudioSource.isYouTubeTrack(track.id)) {
                _playbackState.value = _playbackState.value.copy(
                    onlineTracksById = _playbackState.value.onlineTracksById + (track.id to track)
                )
            }
            val playlistName = playlists.value.firstOrNull { it.id == playlistId }?.name ?: "playlist"
            _playbackMessages.tryEmit(
                if (added) "Added to $playlistName" else "Already in $playlistName"
            )
        }
    }

    fun removeTrackFromPlaylist(playlistId: String, trackId: String) {
        viewModelScope.launch {
            playlistRepository.removeTrackFromPlaylist(playlistId, trackId)
        }
    }

    fun moveTrackInPlaylist(playlistId: String, fromIndex: Int, toIndex: Int) {
        viewModelScope.launch {
            playlistRepository.moveTrackInPlaylist(playlistId, fromIndex, toIndex)
        }
    }

    fun playPlaylist(
        playlist: UserPlaylist,
        startIndex: Int = 0,
        shuffle: Boolean = false,
        onReady: (() -> Unit)? = null
    ) {
        if (playlist.tracks.isEmpty()) {
            _playbackErrors.tryEmit("This playlist has no songs yet.")
            return
        }
        val ordered = PlaylistEngine.buildQueue(
            tracks = playlist.tracks,
            startIndex = startIndex,
            shuffle = shuffle
        )
        if (ordered.isEmpty()) return

        // Register all YouTube track snapshots in memory so Now Playing / Mini Player display cleanly.
        val onlineEntries = ordered.filter { YouTubeAudioSource.isYouTubeTrack(it.id) }
        if (onlineEntries.isNotEmpty()) {
            _playbackState.value = _playbackState.value.copy(
                onlineTracksById = _playbackState.value.onlineTracksById + onlineEntries.associateBy { it.id }
            )
        }

        val allLocal = onlineEntries.isEmpty()
        val allOnline = onlineEntries.size == ordered.size

        when {
            allLocal -> {
                mixedPlaybackQueue = emptyList()
                mixedPlaybackIndex = -1
                playTrack(ordered.first().id, queueOverride = ordered)
                onReady?.invoke()
            }

            allOnline -> {
                mixedPlaybackQueue = emptyList()
                mixedPlaybackIndex = -1
                playOnlineTrack(ordered.first(), queueOverride = ordered, onReady = onReady)
            }

            else -> {
                // Mixed local + YouTube playlist: keep the ordered queue locally and resolve online URLs just before playing.
                mixedPlaybackQueue = ordered
                mixedPlaybackIndex = 0
                playMixedQueueEntry(ordered.first(), onReady = onReady)
            }
        }
    }

    private fun advanceMixedQueue(delta: Int) {
        val queue = mixedPlaybackQueue
        if (queue.isEmpty()) return
        val nextIndex = (mixedPlaybackIndex + delta).let { candidate ->
            when {
                candidate < 0 -> queue.lastIndex
                candidate >= queue.size -> 0
                else -> candidate
            }
        }
        mixedPlaybackIndex = nextIndex
        playMixedQueueEntry(queue[nextIndex])
    }

    private fun playMixedQueueEntry(track: Track, onReady: (() -> Unit)? = null) {
        if (YouTubeAudioSource.isYouTubeTrack(track.id)) {
            playOnlineTrack(track, queueOverride = listOf(track), keepMixedQueue = true, onReady = onReady)
        } else {
            playTrack(track.id, queueOverride = listOf(track), keepMixedQueue = true)
            onReady?.invoke()
        }
    }

    // Focus timer actions (delegated to pure Kotlin FocusTimerEngine + persisted locally)
    fun selectTimerPreset(preset: TimerPreset) {
        persistActiveFocusSessionIfNeeded(completed = false)
        volumeFadeJob?.cancel()
        mediaController?.volume = 1f
        val updated = FocusTimerEngine.selectPreset(_focusTimerState.value, preset)
        _focusTimerState.value = updated
        persistFocusSettings(updated)
    }

    fun updateCustomFocusMinutes(minutes: Int) {
        val updated = FocusTimerEngine.updateCustomFocusMinutes(_focusTimerState.value, minutes)
        _focusTimerState.value = updated
        persistFocusSettings(updated)
    }

    fun updateCustomBreakMinutes(minutes: Int) {
        val updated = FocusTimerEngine.updateCustomBreakMinutes(_focusTimerState.value, minutes)
        _focusTimerState.value = updated
        persistFocusSettings(updated)
    }

    fun setBreakAudioMode(mode: BreakAudioMode) {
        val updated = FocusTimerEngine.setBreakAudioMode(_focusTimerState.value, mode)
        _focusTimerState.value = updated
        persistFocusSettings(updated)
        if (updated.isRunning && updated.phase == TimerPhase.BREAK) {
            handleBreakAudio(mode)
        }
    }

    fun selectFocusPlaylist(playlistKey: String) {
        val updated = FocusTimerEngine.setPlaylistKey(_focusTimerState.value, playlistKey)
        _focusTimerState.value = updated
        persistFocusSettings(updated)
        if (updated.isRunning && updated.phase == TimerPhase.FOCUS) {
            startOrResumeFocusPlaylist()
        }
    }

    fun switchTimerPhase(targetPhase: TimerPhase) {
        val current = _focusTimerState.value
        if (current.phase == TimerPhase.FOCUS && targetPhase == TimerPhase.BREAK) {
            persistActiveFocusSessionIfNeeded(completed = false)
        }
        val keepRunning = current.isRunning
        val updated = FocusTimerEngine.switchPhase(current, targetPhase, keepRunning = keepRunning)
        _focusTimerState.value = updated
        if (keepRunning) {
            if (targetPhase == TimerPhase.BREAK) {
                persistDailyFocusHistory(updated.dailyFocusSeconds)
                handleBreakAudio(updated.breakAudioMode)
            } else {
                if (activeFocusSessionStartMs == null) {
                    activeFocusSessionStartMs = System.currentTimeMillis()
                    activeFocusSessionSeconds = 0
                }
                startOrResumeFocusPlaylist()
            }
        } else {
            volumeFadeJob?.cancel()
            mediaController?.volume = 1f
        }
    }

    fun toggleTimerRunning() {
        val current = _focusTimerState.value
        val updated = FocusTimerEngine.toggleStartPause(current)
        _focusTimerState.value = updated

        if (updated.isRunning) {
            if (updated.phase == TimerPhase.FOCUS) {
                if (activeFocusSessionStartMs == null) {
                    activeFocusSessionStartMs = System.currentTimeMillis()
                    activeFocusSessionSeconds = 0
                }
                startOrResumeFocusPlaylist()
            } else {
                handleBreakAudio(updated.breakAudioMode)
            }
        } else {
            volumeFadeJob?.cancel()
            if (current.phase == TimerPhase.FOCUS) {
                persistDailyFocusHistory(updated.dailyFocusSeconds)
                mediaController?.pause()
            }
            mediaController?.volume = 1f
        }
    }

    fun resetTimer() {
        persistActiveFocusSessionIfNeeded(completed = false)
        volumeFadeJob?.cancel()
        mediaController?.volume = 1f
        val current = _focusTimerState.value
        if (current.dailyFocusSeconds.isNotEmpty()) {
            persistDailyFocusHistory(current.dailyFocusSeconds)
        }
        _focusTimerState.value = FocusTimerEngine.reset(current)
    }

    fun currentFocusPlaylistOptions(): List<FocusPlaylistOption> =
        FocusTimerEngine.buildPlaylistOptions(
            library = _playbackState.value.library,
            calmQueueIds = _playbackState.value.calmQueueIds
        )

    fun recentFocusDayEntries(): List<Triple<String, String, Int>> =
        FocusPreferencesRepository.recentDayEntries(_focusTimerState.value.dailyFocusSeconds, days = 7)

    // Offline My Stats helpers & CSV export
    private fun isFocusAudioActive(): Boolean {
        val focus = _focusTimerState.value
        return focus.isRunning && focus.phase == TimerPhase.FOCUS
    }

    private fun resolveTrackInfo(trackId: String): Pair<String, String> {
        val state = _playbackState.value
        val localOrOnline = libraryTrackById[trackId]
            ?: state.onlineTracksById[trackId]
            ?: state.recoveredTracksById[trackId]
            ?: state.library.firstOrNull { it.id == trackId }
        if (localOrOnline != null) {
            return localOrOnline.title.ifBlank { "Untitled track" } to
                localOrOnline.artist.ifBlank { "Unknown artist" }
        }
        val mediaItem = mediaController?.currentMediaItem?.takeIf { it.mediaId == trackId }
        val metaTitle = mediaItem?.mediaMetadata?.title?.toString().orEmpty()
        val metaArtist = mediaItem?.mediaMetadata?.artist?.toString().orEmpty()
        return metaTitle.ifBlank { "Untitled track" } to metaArtist.ifBlank { "Unknown artist" }
    }

    private fun resolveTrackDurationSeconds(trackId: String): Int {
        val state = _playbackState.value
        val track = libraryTrackById[trackId]
            ?: state.onlineTracksById[trackId]
            ?: state.recoveredTracksById[trackId]
            ?: state.library.firstOrNull { it.id == trackId }
        return track?.durationSeconds ?: 0
    }

    private fun recordPlayIfNeeded(trackId: String) {
        val token = "$trackId@$playTransitionSeq"
        if (lastLoggedPlayToken == token) return
        lastLoggedPlayToken = token
        recordPlayEvent(trackId)
    }

    private fun recordPlayEvent(trackId: String) {
        val (title, artist) = resolveTrackInfo(trackId)
        val nowMs = System.currentTimeMillis()
        val dateKey = FocusPreferencesRepository.todayDateKey()
        val hourOfDay = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        val duringFocus = isFocusAudioActive()
        statsWriteScope.launch {
            analysisRepository.recordListeningEvent(
                ListeningEvent(
                    timestampMs = nowMs,
                    dateKey = dateKey,
                    hourOfDay = hourOfDay,
                    trackId = trackId,
                    trackTitle = title,
                    artist = artist,
                    eventType = ListeningEventType.PLAY,
                    listenedSeconds = 0,
                    duringFocusSession = duringFocus
                )
            )
        }
    }

    private fun recordSkipEvent(trackId: String, duringFocus: Boolean) {
        val (title, artist) = resolveTrackInfo(trackId)
        val nowMs = System.currentTimeMillis()
        val dateKey = FocusPreferencesRepository.todayDateKey()
        val hourOfDay = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        statsWriteScope.launch {
            analysisRepository.recordListeningEvent(
                ListeningEvent(
                    timestampMs = nowMs,
                    dateKey = dateKey,
                    hourOfDay = hourOfDay,
                    trackId = trackId,
                    trackTitle = title,
                    artist = artist,
                    eventType = ListeningEventType.SKIP,
                    listenedSeconds = 0,
                    duringFocusSession = duringFocus
                )
            )
        }
    }

    private fun flushPendingListenTime(force: Boolean) {
        val trackId = pendingListenTrackId ?: return
        val wholeSeconds = (pendingListenMs / 1000L).toInt()
        val minSeconds = if (force) 1 else 5
        if (wholeSeconds < minSeconds) return

        pendingListenMs -= wholeSeconds * 1000L
        val duringFocus = pendingListenDuringFocus || isFocusAudioActive()
        if (force) {
            pendingListenDuringFocus = isFocusAudioActive()
        }
        val (title, artist) = resolveTrackInfo(trackId)
        val nowMs = System.currentTimeMillis()
        val dateKey = FocusPreferencesRepository.todayDateKey()
        val hourOfDay = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        statsWriteScope.launch {
            analysisRepository.recordListeningEvent(
                ListeningEvent(
                    timestampMs = nowMs,
                    dateKey = dateKey,
                    hourOfDay = hourOfDay,
                    trackId = trackId,
                    trackTitle = title,
                    artist = artist,
                    eventType = ListeningEventType.LISTEN,
                    listenedSeconds = wholeSeconds,
                    duringFocusSession = duringFocus
                )
            )
        }
    }

    private fun persistActiveFocusSessionIfNeeded(completed: Boolean) {
        val seconds = activeFocusSessionSeconds
        val startMs = activeFocusSessionStartMs
        activeFocusSessionStartMs = null
        activeFocusSessionSeconds = 0
        if (startMs == null || (!completed && seconds < 10)) return

        val state = _focusTimerState.value
        val nowMs = System.currentTimeMillis()
        val dateKey = FocusPreferencesRepository.todayDateKey()
        statsWriteScope.launch {
            analysisRepository.recordFocusSession(
                FocusSessionRecord(
                    startedAtMs = startMs,
                    endedAtMs = nowMs,
                    dateKey = dateKey,
                    presetName = state.selectedPreset.name,
                    plannedMinutes = state.activeFocusMinutes,
                    actualSeconds = seconds.coerceAtLeast(1),
                    completed = completed
                )
            )
        }
    }

    fun clearMyStats() {
        viewModelScope.launch(Dispatchers.IO) {
            analysisRepository.clearListeningStats()
        }
    }

    suspend fun exportMyStatsCsv(destinationUri: Uri): Boolean = withContext(Dispatchers.IO) {
        try {
            val events = analysisRepository.listeningEvents.first()
            val sessions = analysisRepository.focusSessions.first()
            val summary = StatsEngine.computeSummary(
                events = events,
                focusSessions = sessions,
                weekDays = buildWeekDayPairs(days = 7),
                dailyFocusSecondsFallback = _focusTimerState.value.dailyFocusSeconds
            )
            val csv = StatsEngine.exportToCsv(summary, events, sessions)
            val stream = getApplication<Application>().contentResolver.openOutputStream(destinationUri)
                ?: return@withContext false
            stream.bufferedWriter(Charsets.UTF_8).use { writer ->
                writer.write(csv)
            }
            true
        } catch (_: Exception) {
            false
        }
    }

    private fun buildWeekDayPairs(days: Int = 7): List<Pair<String, String>> {
        val keyFormat = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val labelFormat = SimpleDateFormat("EEE", Locale.getDefault())
        val cal = Calendar.getInstance()
        cal.add(Calendar.DAY_OF_YEAR, -(days - 1))
        return buildList {
            repeat(days) {
                val key = keyFormat.format(cal.time)
                val label = labelFormat.format(cal.time).take(2)
                add(key to label)
                cal.add(Calendar.DAY_OF_YEAR, 1)
            }
        }
    }

    // Theme actions (saved locally via DataStore)
    fun selectStyle(styleId: ShurStyleId) {
        viewModelScope.launch {
            val defaultPreset = ShurPresets.defaultPresetIdForStyle(styleId)
            themeRepository.saveStyleAndPreset(styleId, defaultPreset)
        }
    }

    fun selectPreset(presetId: String) {
        viewModelScope.launch {
            val currentStyle = themeRepository.preferences.first().selectedStyleId
            themeRepository.saveStyleAndPreset(currentStyle, presetId)
        }
    }

    fun selectTheme(themeId: ShurThemeId) {
        viewModelScope.launch {
            themeRepository.saveThemeId(themeId)
        }
    }

    /**
     * Generates a theme JSON via Gemini (Firebase AI Logic), validates colours/font/radius/contrast,
     * and opens a live preview styled under the currently selected theme style before saving offline.
     */
    fun generateCustomThemeWithGemini(prompt: String) {
        if (_themeGenerationState.value is ThemeGenerationUiState.Loading) return
        val cleanPrompt = prompt.trim()
        if (cleanPrompt.isEmpty()) {
            _themeGenerationState.value = ThemeGenerationUiState.Error(
                message = "Enter a short theme description first."
            )
            return
        }

        viewModelScope.launch {
            _themeGenerationState.value = ThemeGenerationUiState.Loading
            try {
                val activeStyle = themeRepository.preferences.first().selectedStyleId
                val rawJson = themeGenerator.generateThemeJson(cleanPrompt)
                if (rawJson.isBlank()) {
                    _themeGenerationState.value = ThemeGenerationUiState.Error(
                        message = "Gemini returned an empty response."
                    )
                    return@launch
                }

                val validation = withContext(Dispatchers.Default) {
                    CustomThemeJsonEngine.validateAndBuild(rawJson)
                }
                when (validation) {
                    is CustomThemeValidationResult.Valid -> {
                        val taggedDraft = validation.draft.copy(styleId = activeStyle)
                        val styledSpec = ShurPresets.applyStyleToCustomTheme(validation.spec, activeStyle)
                        _themeGenerationState.value = ThemeGenerationUiState.Preview(
                            draft = taggedDraft,
                            spec = styledSpec,
                            contrast = validation.contrast,
                            rawJson = rawJson,
                            prompt = cleanPrompt
                        )
                    }

                    is CustomThemeValidationResult.Invalid -> {
                        _themeGenerationState.value = ThemeGenerationUiState.Error(
                            message = validation.reason,
                            rawJson = validation.rawJson,
                            contrast = validation.contrast
                        )
                    }
                }
            } catch (e: TimeoutCancellationException) {
                Log.e("ShurViewModel", "Theme generation timed out", e)
                _themeGenerationState.value = ThemeGenerationUiState.Error(
                    message = "Theme generation timed out. Check your connection and try again."
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e("ShurViewModel", "Gemini theme generation failed", e)
                _themeGenerationState.value = ThemeGenerationUiState.Error(
                    message = e.localizedMessage ?: "Failed to generate theme."
                )
            }
        }
    }

    fun savePreviewedCustomTheme() {
        if (isSavingCustomTheme) return
        val preview = _themeGenerationState.value as? ThemeGenerationUiState.Preview ?: return
        isSavingCustomTheme = true
        viewModelScope.launch {
            try {
                val targetStyle = preview.draft.styleId ?: themeRepository.preferences.first().selectedStyleId
                themeRepository.saveValidatedCustomTheme(preview.draft, preview.prompt, targetStyle)
                _themeGenerationState.value = ThemeGenerationUiState.Idle
            } finally {
                isSavingCustomTheme = false
            }
        }
    }

    fun discardPreviewedTheme() {
        _themeGenerationState.value = ThemeGenerationUiState.Idle
    }

    fun selectSavedCustomTheme(customThemeId: String) {
        viewModelScope.launch {
            val saved = themeRepository.preferences.first()
            val draft = saved.savedCustomThemes.firstOrNull { it.id == customThemeId }
            val styleId = draft?.styleId ?: saved.selectedStyleId
            themeRepository.selectSavedCustomTheme(customThemeId, styleId)
        }
    }

    fun deleteSavedCustomTheme(customThemeId: String) {
        viewModelScope.launch {
            themeRepository.deleteSavedCustomTheme(customThemeId)
        }
    }

    // Offline song recognition (AudioRecord clip -> FFT peaks -> peak-pair hashes -> time-offset match)
    fun hasMicPermission(): Boolean {
        return ContextCompat.checkSelfPermission(
            getApplication(),
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
    }

    fun onMicPermissionDenied() {
        _identifyState.value = _identifyState.value.copy(
            status = IdentifyStatus.PERMISSION_REQUIRED,
            audioLevel = 0f,
            matchedTrack = null
        )
    }

    fun toggleListening() {
        val library = _playbackState.value.library
        if (library.isEmpty()) {
            _identifyState.value = _identifyState.value.copy(
                status = IdentifyStatus.EMPTY_LIBRARY,
                matchedTrack = null,
                audioLevel = 0f
            )
            return
        }

        val currentStatus = _identifyState.value.status
        if (currentStatus == IdentifyStatus.LISTENING || currentStatus == IdentifyStatus.MATCHING) {
            identifyJob?.cancel()
            _identifyState.value = _identifyState.value.copy(
                status = IdentifyStatus.IDLE,
                audioLevel = 0f
            )
            return
        }

        if (!hasMicPermission()) {
            onMicPermissionDenied()
            return
        }

        identifyJob?.cancel()
        identifyJob = viewModelScope.launch {
            _identifyState.value = _identifyState.value.copy(
                status = IdentifyStatus.LISTENING,
                matchedTrack = null,
                audioLevel = 0.15f,
                matchConfidence = 0f,
                alignedHits = 0,
                matchOffsetSeconds = 0
            )

            // Step 1: record ~5 seconds of raw audio from the phone microphone.
            val recorded = recordMicClip(durationMs = 5_000L)
            if (!isActive) return@launch

            if (recorded == null || recorded.samples.size < recorded.sampleRate) {
                _identifyState.value = _identifyState.value.copy(
                    status = IdentifyStatus.NOT_FOUND,
                    matchedTrack = null,
                    audioLevel = 0f,
                    matchConfidence = 0f,
                    alignedHits = 0
                )
                return@launch
            }

            // Step 2: fingerprint the clip and search the local Room database offline.
            _identifyState.value = _identifyState.value.copy(
                status = IdentifyStatus.MATCHING,
                audioLevel = 0f
            )

            val matchResult = withContext(Dispatchers.Default) {
                val queryHashes = AudioFingerprintEngine.fingerprintPcm(
                    samples = recorded.samples,
                    sampleRate = recorded.sampleRate,
                    channelCount = 1
                )
                if (queryHashes.isEmpty()) return@withContext null

                val candidates = analysisRepository.findFingerprintMatches(queryHashes)
                AudioFingerprintEngine.matchByTimeOffset(
                    queryHashes = queryHashes,
                    candidateMatches = candidates
                )
            }

            val matchedTrack = matchResult?.let { result ->
                _playbackState.value.library.firstOrNull { it.id == result.trackId }
            }

            if (matchResult != null && matchedTrack != null) {
                _identifyState.value = _identifyState.value.copy(
                    status = IdentifyStatus.MATCHED,
                    matchedTrack = matchedTrack,
                    audioLevel = 0f,
                    matchConfidence = matchResult.confidence,
                    alignedHits = matchResult.alignedHits,
                    matchOffsetSeconds = AudioFingerprintEngine.framesToSeconds(matchResult.offsetFrames)
                )
            } else {
                _identifyState.value = _identifyState.value.copy(
                    status = IdentifyStatus.NOT_FOUND,
                    matchedTrack = null,
                    audioLevel = 0f,
                    matchConfidence = 0f,
                    alignedHits = matchResult?.alignedHits ?: 0,
                    matchOffsetSeconds = 0
                )
            }
        }
    }

    // Recognition accuracy test actions (real timed mic trial + CSV export)
    fun selectTestCorrectTrack(trackId: String) {
        _testRunState.value = _testRunState.value.copy(selectedCorrectTrackId = trackId)
    }

    fun selectTestNoiseLevel(noiseLevel: NoiseLevel) {
        _testRunState.value = _testRunState.value.copy(selectedNoiseLevel = noiseLevel)
    }

    fun selectTestClipLength(seconds: Int) {
        _testRunState.value = _testRunState.value.copy(selectedClipLengthSeconds = seconds.coerceIn(1, 15))
    }

    fun onTestMicPermissionDenied() {
        _testRunState.value = _testRunState.value.copy(
            isRecording = false,
            isMatching = false,
            audioLevel = 0f,
            micPermissionDenied = true
        )
    }

    fun toggleRecognitionTrialRecording() {
        val current = _testRunState.value
        if (current.isRecording || current.isMatching) {
            testTrialJob?.cancel()
            _testRunState.value = current.copy(
                isRecording = false,
                isMatching = false,
                audioLevel = 0f
            )
            return
        }

        val library = _playbackState.value.library
        val correctTrack = library.firstOrNull { it.id == current.selectedCorrectTrackId }
            ?: _playbackState.value.currentTrack
            ?: library.firstOrNull()
        if (correctTrack == null) return

        if (!hasMicPermission()) {
            onTestMicPermissionDenied()
            return
        }

        val noiseLevel = current.selectedNoiseLevel
        val clipSeconds = current.selectedClipLengthSeconds

        testTrialJob?.cancel()
        testTrialJob = viewModelScope.launch {
            _testRunState.value = _testRunState.value.copy(
                selectedCorrectTrackId = correctTrack.id,
                isRecording = true,
                isMatching = false,
                audioLevel = 0.12f,
                micPermissionDenied = false,
                errorMessageRes = null
            )

            // Step 1: record the requested clip length from the microphone.
            val recorded = recordMicClip(
                durationMs = clipSeconds * 1_000L,
                onLevel = { level ->
                    _testRunState.value = _testRunState.value.copy(audioLevel = level)
                }
            )
            if (!isActive) return@launch

            _testRunState.value = _testRunState.value.copy(
                isRecording = false,
                isMatching = true,
                audioLevel = 0f
            )

            // Step 2: fingerprint + Room lookup + offset match while timing it accurately.
            val timedMatch = withContext(Dispatchers.Default) {
                val startNs = System.nanoTime()
                val matchResult = if (recorded == null || recorded.samples.size < recorded.sampleRate / 2) {
                    null
                } else {
                    val queryHashes = AudioFingerprintEngine.fingerprintPcm(
                        samples = recorded.samples,
                        sampleRate = recorded.sampleRate,
                        channelCount = 1
                    )
                    if (queryHashes.isEmpty()) {
                        null
                    } else {
                        val candidates = analysisRepository.findFingerprintMatches(queryHashes)
                        AudioFingerprintEngine.matchByTimeOffset(
                            queryHashes = queryHashes,
                            candidateMatches = candidates
                        )
                    }
                }
                val elapsedMs = ((System.nanoTime() - startNs) / 1_000_000L).coerceAtLeast(1L)
                matchResult to elapsedMs
            }

            val matchResult = timedMatch.first
            val matchTimeMs = timedMatch.second
            val predictedTrack = matchResult?.let { result ->
                _playbackState.value.library.firstOrNull { it.id == result.trackId }
            }

            val trial = RecognitionTrial(
                timestampMs = System.currentTimeMillis(),
                correctTrackId = correctTrack.id,
                correctSongTitle = correctTrack.title,
                predictedTrackId = predictedTrack?.id,
                predictedSongTitle = predictedTrack?.title ?: "Not found",
                noiseLevel = noiseLevel,
                clipLengthSeconds = clipSeconds,
                matchTimeMs = matchTimeMs,
                alignedHits = matchResult?.alignedHits ?: 0,
                confidence = matchResult?.confidence ?: 0f
            )

            val savedTrial = analysisRepository.saveTrial(trial)
            _testRunState.value = _testRunState.value.copy(
                isRecording = false,
                isMatching = false,
                audioLevel = 0f,
                lastTrialResult = savedTrial
            )
        }
    }

    fun deleteRecognitionTrial(id: Long) {
        viewModelScope.launch(Dispatchers.IO) {
            analysisRepository.deleteTrial(id)
        }
    }

    fun clearRecognitionTrials() {
        viewModelScope.launch(Dispatchers.IO) {
            analysisRepository.clearTrials()
            _testRunState.value = _testRunState.value.copy(lastTrialResult = null)
        }
    }

    suspend fun exportRecognitionTrialsCsv(destinationUri: Uri): Boolean = withContext(Dispatchers.IO) {
        try {
            val csv = RecognitionTestEngine.exportToCsv(recognitionTrials.value)
            val stream = getApplication<Application>().contentResolver.openOutputStream(destinationUri)
                ?: return@withContext false
            stream.bufferedWriter(Charsets.UTF_8).use { writer ->
                writer.write(csv)
            }
            true
        } catch (_: Exception) {
            false
        }
    }

    private data class RecordedClip(val samples: ShortArray, val sampleRate: Int)

    /**
     * Records a short mono 16-bit PCM clip from the microphone while updating the live ring meter.
     * Prefers 16,000 Hz (lightweight and widely supported) and falls back to 44,100 Hz if needed.
     */
    @SuppressLint("MissingPermission")
    private suspend fun recordMicClip(
        durationMs: Long,
        onLevel: (Float) -> Unit = { level ->
            _identifyState.value = _identifyState.value.copy(audioLevel = level)
        }
    ): RecordedClip? = withContext(Dispatchers.IO) {
        val candidateRates = intArrayOf(16_000, 44_100)
        var chosenRate = -1
        var minBuf = 0
        for (rate in candidateRates) {
            val size = AudioRecord.getMinBufferSize(
                rate,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT
            )
            if (size > 0) {
                chosenRate = rate
                minBuf = size
                break
            }
        }
        if (chosenRate <= 0) return@withContext null

        val maxSamples = ((chosenRate.toLong() * durationMs) / 1000L).toInt()
        val recorded = ShortArray(maxSamples)
        var recordedCount = 0

        var recorder: AudioRecord? = null
        try {
            recorder = AudioRecord(
                MediaRecorder.AudioSource.MIC,
                chosenRate,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT,
                (minBuf * 2).coerceAtLeast(4096)
            )
            if (recorder.state != AudioRecord.STATE_INITIALIZED) {
                return@withContext null
            }

            recorder.startRecording()
            val chunk = ShortArray(minBuf.coerceAtLeast(1024))
            val start = System.currentTimeMillis()
            while (isActive && recordedCount < maxSamples && System.currentTimeMillis() - start < durationMs) {
                val read = recorder.read(chunk, 0, chunk.size.coerceAtMost(maxSamples - recordedCount))
                if (read > 0) {
                    System.arraycopy(chunk, 0, recorded, recordedCount, read)
                    recordedCount += read

                    // Compute live loudness (RMS) so the pulsing ring responds to the room audio.
                    var sum = 0.0
                    for (i in 0 until read) {
                        val s = chunk[i].toDouble()
                        sum += s * s
                    }
                    val rms = sqrt(sum / read)
                    val normalized = (rms / 6000.0).toFloat().coerceIn(0.08f, 1.0f)
                    onLevel(normalized)
                }
            }

            if (recordedCount == 0) return@withContext null
            RecordedClip(
                samples = if (recordedCount == recorded.size) recorded else recorded.copyOf(recordedCount),
                sampleRate = chosenRate
            )
        } catch (_: Exception) {
            null
        } finally {
            try {
                recorder?.stop()
            } catch (_: Exception) {
            }
            try {
                recorder?.release()
            } catch (_: Exception) {
            }
        }
    }

    // Online YouTube audio actions (delegated to single-file YouTubeAudioSource; streaming only, no downloads)
    fun updateOnlineQuery(query: String) {
        onlineSuggestionJob?.cancel()
        val trimmed = query.trim()
        if (trimmed.length < YouTubeAudioSource.MIN_SUGGESTION_CHARS) {
            _onlineState.value = _onlineState.value.copy(
                query = query,
                suggestions = emptyList(),
                isLoadingSuggestions = false,
                errorMessage = null
            )
            return
        }

        _onlineState.value = _onlineState.value.copy(
            query = query,
            isLoadingSuggestions = true,
            errorMessage = null
        )

        val app = getApplication<Application>()
        val wifiOnly = _onlineState.value.wifiOnly
        onlineSuggestionJob = viewModelScope.launch {
            delay(300L)
            when (val outcome = YouTubeAudioSource.getSearchSuggestions(app, trimmed, wifiOnly)) {
                is YouTubeAudioSource.Outcome.Success -> {
                    if (_onlineState.value.query.trim() == trimmed) {
                        _onlineState.value = _onlineState.value.copy(
                            suggestions = outcome.value,
                            isLoadingSuggestions = false
                        )
                    }
                }

                is YouTubeAudioSource.Outcome.Failure -> {
                    if (_onlineState.value.query.trim() == trimmed) {
                        _onlineState.value = _onlineState.value.copy(
                            suggestions = emptyList(),
                            isLoadingSuggestions = false
                        )
                    }
                }
            }
        }
    }

    fun selectOnlineSuggestion(suggestion: String) {
        val clean = suggestion.trim()
        if (clean.isEmpty()) return
        onlineSuggestionJob?.cancel()
        _onlineState.value = _onlineState.value.copy(
            query = clean,
            suggestions = emptyList(),
            isLoadingSuggestions = false,
            errorMessage = null
        )
        searchOnlineSongs()
    }

    fun dismissOnlineError() {
        _onlineState.value = _onlineState.value.copy(errorMessage = null)
    }

    fun toggleOnlineWifiOnly(enabled: Boolean) {
        _onlineState.value = _onlineState.value.copy(wifiOnly = enabled, errorMessage = null)
        viewModelScope.launch {
            focusRepository.saveOnlineWifiOnly(enabled)
        }
    }

    fun toggleOnlineAutoplay(enabled: Boolean) {
        _onlineState.value = _onlineState.value.copy(autoplayEnabled = enabled, errorMessage = null)
        viewModelScope.launch {
            focusRepository.saveOnlineAutoplay(enabled)
        }
        if (enabled) {
            val controller = mediaController
            val currentId = controller?.currentMediaItem?.mediaId ?: _playbackState.value.currentTrackId
            if (controller != null && currentId != null && YouTubeAudioSource.isYouTubeTrack(currentId)) {
                maybeEnqueueAutoplayAhead(controller, currentId)
            }
        }
    }

    fun searchOnlineSongs() {
        onlineSuggestionJob?.cancel()
        val query = _onlineState.value.query.trim()
        if (query.isEmpty()) {
            _onlineState.value = _onlineState.value.copy(
                suggestions = emptyList(),
                isLoadingSuggestions = false,
                errorMessage = "Type a song title or artist name to search."
            )
            return
        }
        if (onlineSearchJob?.isActive == true && activeOnlineSearchQuery == query) {
            return
        }

        val app = getApplication<Application>()
        val wifiOnly = _onlineState.value.wifiOnly
        activeOnlineSearchQuery = query
        onlineSearchJob?.cancel()
        onlineSearchJob = viewModelScope.launch {
            _onlineState.value = _onlineState.value.copy(
                isSearching = true,
                suggestions = emptyList(),
                isLoadingSuggestions = false,
                errorMessage = null
            )
            when (val outcome = YouTubeAudioSource.searchSongs(app, query, wifiOnly)) {
                is YouTubeAudioSource.Outcome.Success -> {
                    _onlineState.value = _onlineState.value.copy(
                        isSearching = false,
                        hasSearched = true,
                        results = outcome.value,
                        errorMessage = null
                    )
                }

                is YouTubeAudioSource.Outcome.Failure -> {
                    _onlineState.value = _onlineState.value.copy(
                        isSearching = false,
                        hasSearched = true,
                        errorMessage = outcome.message
                    )
                }
            }
        }
    }

    fun toggleOnlineQueue(track: Track) {
        val currentQueue = _onlineState.value.queue
        val updatedQueue = if (currentQueue.any { it.id == track.id }) {
            currentQueue.filterNot { it.id == track.id }
        } else {
            currentQueue + track
        }
        _onlineState.value = _onlineState.value.copy(queue = updatedQueue)
        val mergedOnlineMap = _playbackState.value.onlineTracksById + (track.id to track)
        _playbackState.value = _playbackState.value.copy(onlineTracksById = mergedOnlineMap)

        // Proactively warm the first queued item when added if online playback is active.
        val controller = mediaController
        val activeId = controller?.currentMediaItem?.mediaId
        if (activeId != null && YouTubeAudioSource.isYouTubeTrack(activeId)) {
            viewModelScope.launch {
                YouTubeAudioSource.prefetchAudioStream(
                    context = getApplication(),
                    track = track,
                    wifiOnly = _onlineState.value.wifiOnly
                )
            }
        }
    }

    fun clearOnlineQueue() {
        _onlineState.value = _onlineState.value.copy(queue = emptyList())
    }

    fun playOnlineQueue() {
        val queue = _onlineState.value.queue
        if (queue.isEmpty()) return
        playOnlineTrack(queue.first(), queueOverride = queue)
    }

    fun playOnlineTrack(
        track: Track,
        queueOverride: List<Track>? = null,
        keepMixedQueue: Boolean = false,
        onReady: (() -> Unit)? = null
    ) {
        if (!keepMixedQueue && onlinePlayJob?.isActive == true && activeOnlinePlayTrackId == track.id) {
            return
        }
        if (!keepMixedQueue) {
            mixedPlaybackQueue = emptyList()
            mixedPlaybackIndex = -1
        }
        val app = getApplication<Application>()
        val wifiOnly = _onlineState.value.wifiOnly
        val activeQueue = queueOverride ?: _onlineState.value.queue.takeIf { q ->
            q.any { it.id == track.id }
        } ?: listOf(track)

        activeOnlinePlayTrackId = track.id
        onlineRetryCounts.remove(track.id)
        onlineRetryJob?.cancel()
        onlinePreloadJob?.cancel()
        onlineNextPreloadJob?.cancel()
        onlineAutoplayJob?.cancel()
        onlineAutoplayForId = null
        onlinePlayJob?.cancel()
        onlinePlayJob = viewModelScope.launch {
            _onlineState.value = _onlineState.value.copy(
                loadingTrackId = track.id,
                suggestions = emptyList(),
                isLoadingSuggestions = false,
                errorMessage = null
            )

            try {
                // Always fetch a fresh stream URL right before playing so expired preloaded links are never reused.
                var lastFailureMessage: String? = null
                var lastHttpCode: Int? = null
                for (attempt in 0..YouTubeAudioSource.MAX_STREAM_RETRIES) {
                    if (!isActive) return@launch
                    if (attempt > 0) {
                        onlineRetryCounts[track.id] = attempt
                        Log.w(
                            "ShurViewModel",
                            "Retrying fresh YouTube stream URL for ${track.id} (attempt $attempt/${YouTubeAudioSource.MAX_STREAM_RETRIES})"
                        )
                        YouTubeAudioSource.invalidateStreamCache(track.id)
                        delay(300L)
                    }

                    val outcome = YouTubeAudioSource.resolveAudioStream(
                        context = app,
                        track = track,
                        wifiOnly = wifiOnly,
                        forceRefresh = true
                    )
                    when (outcome) {
                        is YouTubeAudioSource.Outcome.Failure -> {
                            lastFailureMessage = outcome.message
                            lastHttpCode = outcome.httpStatusCode
                            Log.w(
                                "ShurViewModel",
                                "Stream resolution failed for ${track.id} (attempt $attempt, retryable=${outcome.isRetryable}, httpCode=${lastHttpCode ?: "none"}): ${outcome.message}"
                            )
                            if (!outcome.isRetryable) {
                                break
                            }
                        }

                        is YouTubeAudioSource.Outcome.Success -> {
                            val resolved = outcome.value
                            val playableTrack = resolved.track.copy(
                                contentUri = resolved.streamUrl,
                                mimeType = resolved.mimeType.orEmpty()
                            )
                            val mediaItem = withContext(Dispatchers.Default) {
                                playableTrack.toMediaItemOrNull()
                            }
                            if (mediaItem == null) {
                                lastFailureMessage = "Could not open audio stream for \"${track.title}\"."
                                continue
                            }

                            playedOnlineHistory.add(resolved.track.id)
                            val updatedOnlineMap = withContext(Dispatchers.Default) {
                                _playbackState.value.onlineTracksById +
                                    activeQueue.associateBy { it.id } +
                                    (resolved.track.id to resolved.track)
                            }

                            val controller = mediaController
                            if (controller != null) {
                                try {
                                    controller.setMediaItems(listOf(mediaItem), 0, 0L)
                                    controller.prepare()
                                    controller.play()
                                } catch (e: Exception) {
                                    val httpCode = YouTubeAudioSource.extractHttpStatusCode(e)
                                    lastHttpCode = httpCode
                                    Log.e(
                                        "ShurViewModel",
                                        "Failed to start online stream for ${track.id} (attempt $attempt, httpCode=${httpCode ?: "none"})",
                                        e
                                    )
                                    YouTubeAudioSource.invalidateStreamCache(track.id)
                                    val httpSuffix = if (httpCode != null) " (HTTP $httpCode)" else ""
                                    lastFailureMessage = "Could not stream \"${track.title}\"$httpSuffix."
                                    continue
                                }
                            }

                            _playbackProgress.value = PlaybackProgressState(
                                positionSeconds = 0,
                                durationSeconds = resolved.track.durationSeconds
                            )
                            _playbackState.value = _playbackState.value.copy(
                                onlineTracksById = updatedOnlineMap,
                                currentTrackId = resolved.track.id,
                                positionSeconds = 0,
                                durationSeconds = resolved.track.durationSeconds,
                                isPlaying = true,
                                isBuffering = true,
                                queueIds = activeQueue.map { it.id }
                            )
                            _onlineState.value = _onlineState.value.copy(
                                loadingTrackId = null,
                                errorMessage = null
                            )
                            onReady?.invoke()

                            if (!keepMixedQueue) {
                                // Pre-resolve upcoming tracks so skips & end-of-song transitions stay snappy.
                                val startIdx = activeQueue.indexOfFirst { it.id == track.id }.coerceAtLeast(0)
                                val upcoming = activeQueue.drop(startIdx + 1).take(3)
                                if (upcoming.isNotEmpty() && controller != null) {
                                    preloadUpcomingOnlineTracks(upcoming, wifiOnly)
                                } else if (_onlineState.value.autoplayEnabled && controller != null) {
                                    scheduleOnlineAutoplay(resolved.track, playImmediatelyIfEnded = false)
                                }
                            }
                            return@launch
                        }
                    }
                }

                val finalMessage = lastFailureMessage ?: "Could not stream \"${track.title}\"."
                Log.w(
                    "ShurViewModel",
                    "Stopped YouTube stream attempts for ${track.id} (httpCode=${lastHttpCode ?: "none"}): $finalMessage"
                )
                _onlineState.value = _onlineState.value.copy(
                    loadingTrackId = null,
                    errorMessage = finalMessage
                )
                _playbackErrors.tryEmit(finalMessage)
            } finally {
                if (activeOnlinePlayTrackId == track.id) {
                    activeOnlinePlayTrackId = null
                }
            }
        }
    }

    /**
     * Fetches a fresh stream URL for a queued/playing YouTube track after an error, 403,
     * or expired preloaded URL, and swaps it into Media3 seamlessly.
     */
    private fun retryOnlineStreamWithFreshUrl(
        trackId: String,
        resumePositionMs: Long,
        isRetry: Boolean,
        causeHttpCode: Int?
    ) {
        val track = resolveOnlineTrack(trackId) ?: run {
            val httpSuffix = if (causeHttpCode != null) " (HTTP $causeHttpCode)" else ""
            val msg = "Could not stream song$httpSuffix. Try playing it again."
            _onlineState.value = _onlineState.value.copy(loadingTrackId = null, errorMessage = msg)
            _playbackErrors.tryEmit(msg)
            return
        }

        val app = getApplication<Application>()
        val wifiOnly = _onlineState.value.wifiOnly
        if (isRetry) {
            onlineRetryCounts[trackId] = (onlineRetryCounts[trackId] ?: 0) + 1
        }
        onlineRetryJob?.cancel()
        onlineRetryJob = viewModelScope.launch {
            _playbackState.value = _playbackState.value.copy(isBuffering = true)
            _onlineState.value = _onlineState.value.copy(loadingTrackId = trackId)
            when (val outcome = YouTubeAudioSource.resolveAudioStream(app, track, wifiOnly, forceRefresh = true)) {
                is YouTubeAudioSource.Outcome.Failure -> {
                    val attemptsUsed = onlineRetryCounts[trackId] ?: 0
                    val httpCode = outcome.httpStatusCode ?: causeHttpCode
                    Log.w(
                        "ShurViewModel",
                        "Fresh URL retry failed for $trackId (attempt $attemptsUsed/${YouTubeAudioSource.MAX_STREAM_RETRIES}, retryable=${outcome.isRetryable}, httpCode=${httpCode ?: "none"}): ${outcome.message}"
                    )
                    if (outcome.isRetryable && attemptsUsed < YouTubeAudioSource.MAX_STREAM_RETRIES) {
                        delay(350L)
                        retryOnlineStreamWithFreshUrl(
                            trackId = trackId,
                            resumePositionMs = resumePositionMs,
                            isRetry = true,
                            causeHttpCode = httpCode
                        )
                    } else {
                        val msg = outcome.message.ifBlank {
                            val httpSuffix = if (httpCode != null) " (HTTP $httpCode)" else ""
                            "Could not stream \"${track.title}\"$httpSuffix. Try playing it again."
                        }
                        _onlineState.value = _onlineState.value.copy(loadingTrackId = null, errorMessage = msg)
                        _playbackState.value = _playbackState.value.copy(isBuffering = false)
                        _playbackErrors.tryEmit(msg)
                    }
                }

                is YouTubeAudioSource.Outcome.Success -> {
                    val resolved = outcome.value
                    val playable = resolved.track.copy(
                        contentUri = resolved.streamUrl,
                        mimeType = resolved.mimeType.orEmpty()
                    )
                    val newItem = withContext(Dispatchers.Default) { playable.toMediaItemOrNull() }
                    val controller = mediaController
                    if (newItem == null || controller == null) {
                        _onlineState.value = _onlineState.value.copy(loadingTrackId = null)
                        _playbackState.value = _playbackState.value.copy(isBuffering = false)
                        return@launch
                    }

                    try {
                        val currentIndex = controller.currentMediaItemIndex
                        if (currentIndex in 0 until controller.mediaItemCount &&
                            controller.getMediaItemAt(currentIndex).mediaId == trackId
                        ) {
                            controller.replaceMediaItem(currentIndex, newItem)
                            controller.seekTo(currentIndex, resumePositionMs.coerceAtLeast(0L))
                        } else {
                            controller.setMediaItems(listOf(newItem), 0, resumePositionMs.coerceAtLeast(0L))
                        }
                        controller.prepare()
                        controller.play()
                        _playbackState.value = _playbackState.value.copy(
                            onlineTracksById = _playbackState.value.onlineTracksById +
                                (resolved.track.id to resolved.track),
                            isPlaying = true,
                            isBuffering = true
                        )
                        _onlineState.value = _onlineState.value.copy(
                            loadingTrackId = null,
                            errorMessage = null
                        )
                    } catch (e: Exception) {
                        val httpCode = YouTubeAudioSource.extractHttpStatusCode(e)
                        Log.e(
                            "ShurViewModel",
                            "Failed applying refreshed stream for $trackId (httpCode=${httpCode ?: "none"})",
                            e
                        )
                        val httpSuffix = if (httpCode != null) " (HTTP $httpCode)" else ""
                        val msg = "Could not stream \"${track.title}\"$httpSuffix. Try playing it again."
                        _onlineState.value = _onlineState.value.copy(loadingTrackId = null, errorMessage = msg)
                        _playbackState.value = _playbackState.value.copy(isBuffering = false)
                        _playbackErrors.tryEmit(msg)
                    }
                }
            }
        }
    }

    /**
     * Ensures the immediate next online track (from the Media3 queue or Online queue) already
     * has its direct HTTPS stream URL extracted and cached in memory before transition.
     */
    private fun preloadNextQueuedOnlineStream(controller: MediaController) {
        val currentIdx = controller.currentMediaItemIndex
        if (currentIdx < 0) return

        val nextControllerItem = if (currentIdx + 1 < controller.mediaItemCount) {
            controller.getMediaItemAt(currentIdx + 1)
        } else null
        val currentId = controller.currentMediaItem?.mediaId

        val candidateTrack = when {
            nextControllerItem != null && YouTubeAudioSource.isYouTubeTrack(nextControllerItem.mediaId) ->
                resolveOnlineTrack(nextControllerItem.mediaId)

            currentId != null && YouTubeAudioSource.isYouTubeTrack(currentId) -> {
                val queue = _onlineState.value.queue
                val idx = queue.indexOfFirst { it.id == currentId }
                if (idx in 0 until queue.lastIndex) queue[idx + 1] else null
            }

            else -> null
        } ?: return

        if (YouTubeAudioSource.getCachedStream(candidateTrack.id) != null) return
        if (onlineNextPreloadJob?.isActive == true) return

        val app = getApplication<Application>()
        val wifiOnly = _onlineState.value.wifiOnly
        onlineNextPreloadJob = viewModelScope.launch {
            val outcome = YouTubeAudioSource.prefetchAudioStream(app, candidateTrack, wifiOnly)
            if (outcome is YouTubeAudioSource.Outcome.Success) {
                val resolved = outcome.value
                _playbackState.value = _playbackState.value.copy(
                    onlineTracksById = _playbackState.value.onlineTracksById +
                        (resolved.track.id to resolved.track)
                )
            }
        }
    }

    private fun preloadUpcomingOnlineTracks(upcoming: List<Track>, wifiOnly: Boolean) {
        val app = getApplication<Application>()
        onlinePreloadJob = viewModelScope.launch {
            var lastResolvedTrack: Track? = null
            for (next in upcoming) {
                if (!isActive) break
                val outcome = YouTubeAudioSource.prefetchAudioStream(app, next, wifiOnly)
                if (outcome is YouTubeAudioSource.Outcome.Success) {
                    val resolved = outcome.value
                    if (YouTubeAudioSource.isStreamExpired(resolved)) {
                        YouTubeAudioSource.invalidateStreamCache(resolved.track.id)
                        continue
                    }
                    val playable = resolved.track.copy(
                        contentUri = resolved.streamUrl,
                        mimeType = resolved.mimeType.orEmpty()
                    )
                    val item = withContext(Dispatchers.Default) { playable.toMediaItemOrNull() } ?: continue
                    val controller = mediaController ?: break
                    try {
                        val alreadyQueued = (0 until controller.mediaItemCount).any { idx ->
                            controller.getMediaItemAt(idx).mediaId == resolved.track.id
                        }
                        if (!alreadyQueued) {
                            controller.addMediaItem(item)
                        }
                        lastResolvedTrack = resolved.track
                        _playbackState.value = _playbackState.value.copy(
                            onlineTracksById = _playbackState.value.onlineTracksById +
                                (resolved.track.id to resolved.track)
                        )
                        syncFromController()
                    } catch (e: Exception) {
                        Log.w("ShurViewModel", "Failed to append queued online item", e)
                    }
                }
            }
            if (isActive && _onlineState.value.autoplayEnabled) {
                val controller = mediaController
                val seed = lastResolvedTrack ?: controller?.currentMediaItem?.mediaId?.let(::resolveOnlineTrack)
                if (controller != null && seed != null) {
                    val remainingAhead = (controller.mediaItemCount - 1 - controller.currentMediaItemIndex).coerceAtLeast(0)
                    if (remainingAhead < 2) {
                        scheduleOnlineAutoplay(seed, playImmediatelyIfEnded = false)
                    }
                }
            }
        }
    }

    private fun resolveOnlineTrack(trackId: String): Track? {
        val state = _playbackState.value
        return state.onlineTracksById[trackId]
            ?: state.recoveredTracksById[trackId]
            ?: _onlineState.value.results.firstOrNull { it.id == trackId }
            ?: _onlineState.value.queue.firstOrNull { it.id == trackId }
    }

    private fun maybeEnqueueAutoplayAhead(controller: MediaController, currentTrackId: String) {
        if (!_onlineState.value.autoplayEnabled) return
        if (!YouTubeAudioSource.isYouTubeTrack(currentTrackId)) return
        val remainingAhead = (controller.mediaItemCount - 1 - controller.currentMediaItemIndex).coerceAtLeast(0)
        if (remainingAhead > 1) return
        val seedId = if (remainingAhead == 1 && controller.currentMediaItemIndex + 1 < controller.mediaItemCount) {
            controller.getMediaItemAt(controller.currentMediaItemIndex + 1).mediaId
        } else {
            currentTrackId
        }
        val seed = resolveOnlineTrack(seedId) ?: resolveOnlineTrack(currentTrackId) ?: return
        scheduleOnlineAutoplay(seed, playImmediatelyIfEnded = false)
    }

    /**
     * Fetches related YouTube tracks before the current song finishes, filters out already-played
     * and already-queued tracks to avoid repeats, and appends the next stream to Media3.
     */
    private fun scheduleOnlineAutoplay(seedTrack: Track, playImmediatelyIfEnded: Boolean) {
        if (!_onlineState.value.autoplayEnabled) return
        if (onlineAutoplayJob?.isActive == true && onlineAutoplayForId == seedTrack.id && !playImmediatelyIfEnded) {
            return
        }
        onlineAutoplayJob?.cancel()
        onlineAutoplayForId = seedTrack.id
        val app = getApplication<Application>()
        val wifiOnly = _onlineState.value.wifiOnly

        onlineAutoplayJob = viewModelScope.launch {
            when (val relatedOutcome = YouTubeAudioSource.getRelatedSongs(app, seedTrack, wifiOnly)) {
                is YouTubeAudioSource.Outcome.Failure -> {
                    if (playImmediatelyIfEnded) {
                        _playbackErrors.tryEmit(relatedOutcome.message)
                    }
                }

                is YouTubeAudioSource.Outcome.Success -> {
                    val controller = mediaController ?: return@launch
                    val activeControllerIds = buildSet {
                        for (i in 0 until controller.mediaItemCount) {
                            add(controller.getMediaItemAt(i).mediaId)
                        }
                    }
                    val excludedIds = playedOnlineHistory +
                        activeControllerIds +
                        _onlineState.value.queue.map { it.id } +
                        seedTrack.id

                    val freshCandidates = relatedOutcome.value.filter { it.id !in excludedIds }
                    if (freshCandidates.isEmpty()) {
                        if (playImmediatelyIfEnded) {
                            _playbackErrors.tryEmit("No more related songs found without repeats.")
                        }
                        return@launch
                    }

                    var appendedCount = 0
                    for (candidate in freshCandidates.take(4)) {
                        if (!isActive || appendedCount >= 2) break
                        when (val resolvedOutcome = YouTubeAudioSource.resolveAudioStream(app, candidate, wifiOnly)) {
                            is YouTubeAudioSource.Outcome.Failure -> continue
                            is YouTubeAudioSource.Outcome.Success -> {
                                val resolved = resolvedOutcome.value
                                if (YouTubeAudioSource.isStreamExpired(resolved)) {
                                    YouTubeAudioSource.invalidateStreamCache(resolved.track.id)
                                    continue
                                }
                                val playable = resolved.track.copy(
                                    contentUri = resolved.streamUrl,
                                    mimeType = resolved.mimeType.orEmpty()
                                )
                                val item = playable.toMediaItemOrNull() ?: continue
                                val liveController = mediaController ?: break
                                try {
                                    liveController.addMediaItem(item)
                                    val newIndex = (liveController.mediaItemCount - 1).coerceAtLeast(0)
                                    _playbackState.value = _playbackState.value.copy(
                                        onlineTracksById = _playbackState.value.onlineTracksById +
                                            (resolved.track.id to resolved.track)
                                    )
                                    syncFromController()
                                    if (playImmediatelyIfEnded &&
                                        appendedCount == 0 &&
                                        (liveController.playbackState == Player.STATE_ENDED || !liveController.isPlaying)
                                    ) {
                                        liveController.seekTo(newIndex, 0L)
                                        liveController.prepare()
                                        liveController.play()
                                    }
                                    appendedCount++
                                } catch (e: Exception) {
                                    Log.w("ShurViewModel", "Failed to append Autoplay item", e)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    private fun Track.toMediaItemOrNull(): MediaItem? {
        val parsedUri = try {
            Uri.parse(contentUri)
        } catch (_: Exception) {
            return null
        }
        val scheme = parsedUri.scheme?.lowercase()
        if (scheme != "content" && scheme != "file" && scheme != "https" && scheme != "http") return null

        val extras = Bundle().apply {
            putInt(EXTRA_DURATION_SEC, durationSeconds)
            putString(EXTRA_FOLDER, folder)
            putString(EXTRA_FORMAT, formatMinimal)
        }
        val metadataBuilder = MediaMetadata.Builder()
            .setTitle(title)
            .setArtist(artist)
            .setAlbumTitle(album)
            .setExtras(extras)
        if (!albumArtUri.isNullOrBlank()) {
            try {
                metadataBuilder.setArtworkUri(Uri.parse(albumArtUri))
            } catch (_: Exception) {
                // Skip invalid artwork URI instead of failing audio playback
            }
        }
        val validMime = mimeType.takeIf { it.isNotBlank() && it.startsWith("audio/") }
        return MediaItem.Builder()
            .setMediaId(id)
            .setUri(parsedUri)
            .setMimeType(validMime)
            .setMediaMetadata(metadataBuilder.build())
            .build()
    }

    private fun MediaItem.toRecoveredTrackOrNull(): Track? {
        val id = mediaId.takeIf { it.isNotBlank() } ?: return null
        val isOnline = YouTubeAudioSource.isYouTubeTrack(id)
        val meta = mediaMetadata
        val extras = meta.extras
        val durSec = extras?.getInt(EXTRA_DURATION_SEC, 0)?.coerceAtLeast(0) ?: 0
        val folder = extras?.getString(EXTRA_FOLDER)?.takeIf { it.isNotBlank() }
            ?: if (isOnline) "YouTube" else "Music"
        val format = extras?.getString(EXTRA_FORMAT)?.takeIf { it.isNotBlank() }
            ?: if (isOnline) "STREAM" else "AUDIO"
        val uriString = if (isOnline) {
            YouTubeAudioSource.watchUrlForId(id)
        } else {
            localConfiguration?.uri?.toString().orEmpty()
        }
        return Track(
            id = id,
            title = meta.title?.toString()?.takeIf { it.isNotBlank() } ?: "Untitled track",
            artist = meta.artist?.toString()?.takeIf { it.isNotBlank() }
                ?: if (isOnline) "YouTube" else "Unknown artist",
            album = meta.albumTitle?.toString()?.takeIf { it.isNotBlank() }
                ?: if (isOnline) "YouTube" else "Local audio",
            year = 0,
            formatMinimal = format,
            formatRetro = format,
            durationSeconds = durSec,
            folder = folder,
            contentUri = uriString,
            albumArtUri = meta.artworkUri?.toString(),
            mimeType = localConfiguration?.mimeType.orEmpty()
        )
    }

    override fun onCleared() {
        flushPendingListenTime(force = true)
        persistActiveFocusSessionIfNeeded(completed = false)
        scanJob?.cancel()
        queueLoadJob?.cancel()
        calmBuildJob?.cancel()
        similarJob?.cancel()
        analysisJob?.cancel()
        volumeFadeJob?.cancel()
        identifyJob?.cancel()
        testTrialJob?.cancel()
        onlineSearchJob?.cancel()
        onlineSuggestionJob?.cancel()
        onlinePlayJob?.cancel()
        onlineRetryJob?.cancel()
        onlinePreloadJob?.cancel()
        onlineNextPreloadJob?.cancel()
        onlineAutoplayJob?.cancel()
        lyricsLoadJob?.cancel()
        lyricsSearchJob?.cancel()
        if (!_playbackState.value.sleepTimer.isActive && volumeFadeJob?.isActive == true) {
            mediaController?.volume = 1f
        }
        mediaController?.removeListener(playerListener)
        controllerFuture?.let { MediaController.releaseFuture(it) }
        mediaController = null
        controllerFuture = null
        super.onCleared()
    }

    companion object {
        private const val EXTRA_DURATION_SEC = "shur_extra_duration_sec"
        private const val EXTRA_FOLDER = "shur_extra_folder"
        private const val EXTRA_FORMAT = "shur_extra_format"
    }
}
