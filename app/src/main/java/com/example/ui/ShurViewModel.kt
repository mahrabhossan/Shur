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
import android.util.Log
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.Timeline
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.example.ai.ThemeGeneratorRepository
import com.example.core.model.CustomThemeJsonEngine
import com.example.core.model.CustomThemeValidationResult
import com.example.core.model.GeneratedThemeDraft
import com.example.core.model.ShurPresets
import com.example.core.model.ShurThemeId
import com.example.core.model.ShurThemeSpec
import com.example.core.model.ThemeContrastReport
import com.example.core.model.Track
import com.example.core.state.AudioFingerprintEngine
import com.example.core.state.AudioMoodEngine
import com.example.core.state.BreakAudioMode
import com.example.core.state.FocusPlaylistOption
import com.example.core.state.FocusTimerEngine
import com.example.core.state.FocusTimerEvent
import com.example.core.state.FocusTimerState
import com.example.core.state.IdentifyState
import com.example.core.state.IdentifyStatus
import com.example.core.state.LibraryAnalysisProgress
import com.example.core.state.LibraryLoadState
import com.example.core.state.LibraryTab
import com.example.core.state.NoiseLevel
import com.example.core.state.PlaybackState
import com.example.core.state.PlayerEngine
import com.example.core.state.RecognitionTestEngine
import com.example.core.state.RecognitionTestRunState
import com.example.core.state.RecognitionTrial
import com.example.core.state.RepeatMode
import com.example.core.state.TimerPhase
import com.example.core.state.TimerPreset
import com.example.core.state.TrackAudioFeatures
import com.example.data.AudioAnalysisRepository
import com.example.data.FocusPreferencesRepository
import com.example.data.LocalAudioAnalyzer
import com.example.data.MediaStoreAudioRepository
import com.example.data.ThemePreferencesRepository
import com.example.online.YouTubeAudioSource
import com.example.playback.ShurMediaService
import com.example.ui.screens.OnlineUiState
import com.google.common.util.concurrent.ListenableFuture
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Calendar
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
    val selectedThemeId: ShurThemeId = ShurThemeId.MINIMAL,
    val selectedSavedCustomId: String? = null,
    val savedCustomThemes: List<GeneratedThemeDraft> = emptyList(),
    val customThemePrompt: String = "",
    val customTheme: ShurThemeSpec? = null,
    val currentHourOfDay: Int = 12,
    val activeSpec: ShurThemeSpec = ShurPresets.Minimal,
    val generationState: ThemeGenerationUiState = ThemeGenerationUiState.Idle
) {
    val isAutoDaytime: Boolean
        get() = ShurPresets.isDaytime(currentHourOfDay)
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
    private val audioAnalyzer = LocalAudioAnalyzer(application)

    private val _currentHour = MutableStateFlow(Calendar.getInstance().get(Calendar.HOUR_OF_DAY))
    private val _themeGenerationState = MutableStateFlow<ThemeGenerationUiState>(ThemeGenerationUiState.Idle)

    val themeState: StateFlow<ThemeUiState> = combine(
        themeRepository.preferences,
        _currentHour,
        _themeGenerationState
    ) { saved, hour, genState ->
        val activeDraft = saved.savedCustomThemes.firstOrNull { it.id == saved.selectedSavedCustomId }
            ?: saved.savedCustomThemes.firstOrNull()
        val customSpec = activeDraft?.let { CustomThemeJsonEngine.buildThemeSpec(it) }
            ?: if (saved.customThemePrompt.isNotBlank()) {
                ShurPresets.parseCustomThemePrompt(saved.customThemePrompt)
            } else {
                null
            }
        val resolved = ShurPresets.resolveEffectiveTheme(
            selectedId = saved.selectedThemeId,
            hourOfDay = hour,
            customTheme = customSpec
        )
        ThemeUiState(
            selectedThemeId = saved.selectedThemeId,
            selectedSavedCustomId = activeDraft?.id,
            savedCustomThemes = saved.savedCustomThemes,
            customThemePrompt = saved.customThemePrompt,
            customTheme = customSpec,
            currentHourOfDay = hour,
            activeSpec = resolved,
            generationState = genState
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = ThemeUiState(
            currentHourOfDay = _currentHour.value,
            activeSpec = ShurPresets.resolveEffectiveTheme(ShurThemeId.MINIMAL, _currentHour.value, null)
        )
    )

    private val _playbackState = MutableStateFlow(PlaybackState())
    val playbackState: StateFlow<PlaybackState> = _playbackState.asStateFlow()

    private val _focusTimerState = MutableStateFlow(FocusTimerState())
    val focusTimerState: StateFlow<FocusTimerState> = _focusTimerState.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _libraryTab = MutableStateFlow(LibraryTab.SONGS)
    val libraryTab: StateFlow<LibraryTab> = _libraryTab.asStateFlow()

    private val _identifyState = MutableStateFlow(IdentifyState())
    val identifyState: StateFlow<IdentifyState> = _identifyState.asStateFlow()

    private val _playbackErrors = MutableSharedFlow<String?>(extraBufferCapacity = 1)
    val playbackErrors: SharedFlow<String?> = _playbackErrors.asSharedFlow()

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

    private var controllerFuture: ListenableFuture<MediaController>? = null
    private var mediaController: MediaController? = null
    private var identifyJob: Job? = null
    private var testTrialJob: Job? = null
    private var volumeFadeJob: Job? = null
    private var analysisJob: Job? = null
    private var onlineSearchJob: Job? = null
    private var onlinePlayJob: Job? = null
    private var onlinePreloadJob: Job? = null

    private val playerListener = object : Player.Listener {
        override fun onIsPlayingChanged(isPlaying: Boolean) {
            syncFromController()
        }

        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            syncFromController()
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            syncFromController()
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

        override fun onPlayerError(error: PlaybackException) {
            Log.e("ShurViewModel", "Playback error: ${error.errorCodeName}", error)
            val currentId = _playbackState.value.currentTrackId
            val isOnline = YouTubeAudioSource.isYouTubeTrack(currentId)
            if (isOnline) {
                // Drop expired stream URL so retrying fetches a fresh link.
                YouTubeAudioSource.invalidateStreamCache(currentId)
            }
            val title = _playbackState.value.currentTrack?.title
            val detail = error.errorCodeName.takeIf { it.isNotBlank() }
            val message = when {
                isOnline && !title.isNullOrBlank() -> "Could not stream \"$title\". Try playing it again."
                !title.isNullOrBlank() && detail != null -> "Could not play \"$title\" ($detail)"
                !title.isNullOrBlank() -> "Could not play \"$title\""
                else -> null
            }
            if (isOnline && message != null) {
                _onlineState.value = _onlineState.value.copy(errorMessage = message)
            }
            _playbackErrors.tryEmit(message)
            syncFromController()
        }
    }

    init {
        connectMediaController()
        restoreCalmQueue()
        restoreFocusPreferences()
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

    private fun connectMediaController() {
        val app = getApplication<Application>()
        val token = SessionToken(app, ComponentName(app, ShurMediaService::class.java))
        val future = MediaController.Builder(app, token).buildAsync()
        controllerFuture = future
        future.addListener(
            {
                try {
                    val controller = future.get()
                    mediaController = controller
                    controller.addListener(playerListener)
                    syncFromController()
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
                    val posSec = (controller.currentPosition.coerceAtLeast(0L) / 1000L).toInt()
                    val durMs = controller.duration
                    val durSec = if (durMs > 0L) (durMs / 1000L).toInt() else _playbackState.value.durationSeconds
                    _playbackState.value = _playbackState.value.copy(
                        positionSeconds = posSec,
                        durationSeconds = durSec,
                        isPlaying = true
                    )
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
            _onlineState.value = _onlineState.value.copy(wifiOnly = saved.onlineWifiOnly)
        }
    }

    private fun startFocusTicker() {
        viewModelScope.launch {
            while (isActive) {
                delay(1_000L)
                val current = _focusTimerState.value
                if (current.isRunning) {
                    val todayKey = FocusPreferencesRepository.todayDateKey()
                    val result = FocusTimerEngine.tickOneSecondWithEvent(current, todayKey)
                    _focusTimerState.value = result.state
                    if (result.shouldPersistFocusSeconds) {
                        persistDailyFocusHistory(result.state.dailyFocusSeconds)
                    }
                    when (result.event) {
                        FocusTimerEvent.ENTERED_BREAK -> handleBreakAudio(result.state.breakAudioMode)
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
        val posSec = (controller.currentPosition.coerceAtLeast(0L) / 1000L).toInt()
        val durMs = controller.duration
        val fallbackDur = _playbackState.value.library.firstOrNull { it.id == currentMediaId }?.durationSeconds ?: 0
        val durSec = if (durMs > 0L) (durMs / 1000L).toInt() else fallbackDur
        val repeat = when (controller.repeatMode) {
            Player.REPEAT_MODE_ONE -> RepeatMode.ONE
            Player.REPEAT_MODE_ALL -> RepeatMode.ALL
            else -> RepeatMode.OFF
        }
        val activeQueueIds = buildList {
            for (i in 0 until controller.mediaItemCount) {
                add(controller.getMediaItemAt(i).mediaId)
            }
        }

        _playbackState.value = _playbackState.value.copy(
            currentTrackId = currentMediaId ?: _playbackState.value.currentTrackId,
            isPlaying = controller.isPlaying,
            positionSeconds = posSec,
            durationSeconds = durSec,
            shuffleEnabled = controller.shuffleModeEnabled,
            repeatMode = repeat,
            queueIds = activeQueueIds
        )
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
        viewModelScope.launch {
            _playbackState.value = _playbackState.value.copy(loadState = LibraryLoadState.LOADING)
            val tracks = mediaStoreRepository.queryLocalTracks()
            val validIds = tracks.map { it.id }.toSet()
            val current = _playbackState.value
            val filteredCalmIds = current.calmQueueIds.filter { it in validIds }
            val safeCurrentId = current.currentTrackId?.takeIf { it in validIds }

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

    // Player actions powered by Media3 MediaController
    fun playTrack(trackId: String, queueOverride: List<Track>? = null) {
        val library = _playbackState.value.library
        val candidateQueue = (queueOverride ?: library).filter { it.contentUri.isNotBlank() }
        val paired = candidateQueue.mapNotNull { track ->
            track.toMediaItemOrNull()?.let { track to it }
        }
        val startIndex = paired.indexOfFirst { it.first.id == trackId }
        if (paired.isEmpty() || startIndex < 0) {
            _playbackErrors.tryEmit("Could not play this audio file")
            return
        }

        val queueTracks = paired.map { it.first }
        val mediaItems = paired.map { it.second }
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
                return
            }
        }

        _playbackState.value = PlayerEngine.playTrack(
            _playbackState.value.copy(queueIds = queueTracks.map { it.id }),
            trackId
        )
    }

    fun playCalmQueue(startTrackId: String? = null) {
        val calmTracks = _playbackState.value.calmQueueTracks
        if (calmTracks.isEmpty()) return
        val targetId = startTrackId ?: calmTracks.first().id
        playTrack(trackId = targetId, queueOverride = calmTracks)
    }

    /**
     * Ranks the user's library by closest tempo (BPM) and energy to [trackId],
     * then immediately plays the seed song followed by the closest matches.
     */
    fun playSimilar(trackId: String) {
        val library = _playbackState.value.library
        val seed = library.firstOrNull { it.id == trackId } ?: return
        val queue = AudioMoodEngine.buildSimilarQueue(
            seedTrack = seed,
            allTracks = library,
            featuresById = audioFeatures.value
        )
        if (queue.isEmpty()) return
        playTrack(trackId = queue.first().id, queueOverride = queue)
    }

    /**
     * Picks the calmest songs based on analysed energy & tempo, saves them as the
     * Calm queue, and optionally starts playing right away.
     */
    fun buildAndPlayAutoCalmQueue(startPlayback: Boolean = true) {
        val library = _playbackState.value.library
        if (library.isEmpty()) return
        val calmTracks = AudioMoodEngine.buildCalmQueue(
            allTracks = library,
            featuresById = audioFeatures.value
        )
        if (calmTracks.isEmpty()) return
        val calmIds = calmTracks.map { it.id }
        _playbackState.value = _playbackState.value.copy(calmQueueIds = calmIds)
        viewModelScope.launch {
            themeRepository.saveCalmQueueIds(calmIds)
        }
        if (startPlayback) {
            playTrack(trackId = calmTracks.first().id, queueOverride = calmTracks)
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
                if (YouTubeAudioSource.isYouTubeTrack(currentId) && onlineQueue.isNotEmpty()) {
                    val idx = onlineQueue.indexOfFirst { it.id == currentId }
                    val nextTrack = onlineQueue.getOrNull(idx + 1) ?: onlineQueue.first()
                    playOnlineTrack(nextTrack, queueOverride = onlineQueue)
                    return
                }
                controller.seekTo(0, 0L)
                controller.play()
            } catch (e: Exception) {
                Log.e("ShurViewModel", "Failed to skip to next track", e)
                _playbackErrors.tryEmit("Could not play this audio file")
            }
        } else {
            _playbackState.value = PlayerEngine.next(_playbackState.value)
        }
    }

    fun previousTrack() {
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
            _playbackState.value = PlayerEngine.previous(_playbackState.value)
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
        _playbackState.value = PlayerEngine.seekToFraction(_playbackState.value, safeFraction)
    }

    fun shuffleAll() {
        val paired = _playbackState.value.library
            .filter { it.contentUri.isNotBlank() }
            .mapNotNull { track -> track.toMediaItemOrNull()?.let { track to it } }
        if (paired.isEmpty()) {
            _playbackErrors.tryEmit("Could not play this audio file")
            return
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
                return
            }
        }
        _playbackState.value = _playbackState.value.copy(
            shuffleEnabled = true,
            currentTrackId = tracks[startIndex].id,
            positionSeconds = 0,
            durationSeconds = tracks[startIndex].durationSeconds,
            isPlaying = true,
            queueIds = tracks.map { it.id }
        )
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

    // Focus timer actions (delegated to pure Kotlin FocusTimerEngine + persisted locally)
    fun selectTimerPreset(preset: TimerPreset) {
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
        val keepRunning = current.isRunning
        val updated = FocusTimerEngine.switchPhase(current, targetPhase, keepRunning = keepRunning)
        _focusTimerState.value = updated
        if (keepRunning) {
            if (targetPhase == TimerPhase.BREAK) {
                persistDailyFocusHistory(updated.dailyFocusSeconds)
                handleBreakAudio(updated.breakAudioMode)
            } else {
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

    // Theme actions (saved locally via DataStore)
    fun selectTheme(themeId: ShurThemeId) {
        viewModelScope.launch {
            themeRepository.saveThemeId(themeId)
        }
    }

    /**
     * Generates a theme JSON via Gemini (Firebase AI Logic), validates colours/font/radius/contrast,
     * and opens a live preview before saving offline. Rejects low text contrast honestly.
     */
    fun generateCustomThemeWithGemini(prompt: String) {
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
                val rawJson = themeGenerator.generateThemeJson(cleanPrompt)
                if (rawJson.isBlank()) {
                    _themeGenerationState.value = ThemeGenerationUiState.Error(
                        message = "Gemini returned an empty response."
                    )
                    return@launch
                }

                when (val validation = CustomThemeJsonEngine.validateAndBuild(rawJson)) {
                    is CustomThemeValidationResult.Valid -> {
                        _themeGenerationState.value = ThemeGenerationUiState.Preview(
                            draft = validation.draft,
                            spec = validation.spec,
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
        val preview = _themeGenerationState.value as? ThemeGenerationUiState.Preview ?: return
        viewModelScope.launch {
            themeRepository.saveValidatedCustomTheme(preview.draft, preview.prompt)
            _themeGenerationState.value = ThemeGenerationUiState.Idle
        }
    }

    fun discardPreviewedTheme() {
        _themeGenerationState.value = ThemeGenerationUiState.Idle
    }

    fun selectSavedCustomTheme(customThemeId: String) {
        viewModelScope.launch {
            themeRepository.selectSavedCustomTheme(customThemeId)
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
        _onlineState.value = _onlineState.value.copy(query = query, errorMessage = null)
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

    fun searchOnlineSongs() {
        val query = _onlineState.value.query.trim()
        if (query.isEmpty()) {
            _onlineState.value = _onlineState.value.copy(
                errorMessage = "Type a song title or artist name to search."
            )
            return
        }

        val app = getApplication<Application>()
        val wifiOnly = _onlineState.value.wifiOnly
        onlineSearchJob?.cancel()
        onlineSearchJob = viewModelScope.launch {
            _onlineState.value = _onlineState.value.copy(
                isSearching = true,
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
        onReady: (() -> Unit)? = null
    ) {
        val app = getApplication<Application>()
        val wifiOnly = _onlineState.value.wifiOnly
        val activeQueue = queueOverride ?: _onlineState.value.queue.takeIf { q ->
            q.any { it.id == track.id }
        } ?: listOf(track)

        onlinePreloadJob?.cancel()
        onlinePlayJob?.cancel()
        onlinePlayJob = viewModelScope.launch {
            _onlineState.value = _onlineState.value.copy(
                loadingTrackId = track.id,
                errorMessage = null
            )

            when (val outcome = YouTubeAudioSource.resolveAudioStream(app, track, wifiOnly)) {
                is YouTubeAudioSource.Outcome.Failure -> {
                    _onlineState.value = _onlineState.value.copy(
                        loadingTrackId = null,
                        errorMessage = outcome.message
                    )
                    _playbackErrors.tryEmit(outcome.message)
                }

                is YouTubeAudioSource.Outcome.Success -> {
                    val resolved = outcome.value
                    val playableTrack = resolved.track.copy(
                        contentUri = resolved.streamUrl,
                        mimeType = resolved.mimeType.orEmpty()
                    )
                    val mediaItem = playableTrack.toMediaItemOrNull()
                    if (mediaItem == null) {
                        val msg = "Could not open audio stream for \"${track.title}\"."
                        _onlineState.value = _onlineState.value.copy(
                            loadingTrackId = null,
                            errorMessage = msg
                        )
                        _playbackErrors.tryEmit(msg)
                        return@launch
                    }

                    val updatedOnlineMap = _playbackState.value.onlineTracksById +
                        activeQueue.associateBy { it.id } +
                        (resolved.track.id to resolved.track)

                    val controller = mediaController
                    if (controller != null) {
                        try {
                            controller.setMediaItems(listOf(mediaItem), 0, 0L)
                            controller.prepare()
                            controller.play()
                        } catch (e: Exception) {
                            Log.e("ShurViewModel", "Failed to start online stream", e)
                            val msg = "Could not stream \"${track.title}\"."
                            _onlineState.value = _onlineState.value.copy(
                                loadingTrackId = null,
                                errorMessage = msg
                            )
                            _playbackErrors.tryEmit(msg)
                            return@launch
                        }
                    }

                    _playbackState.value = _playbackState.value.copy(
                        onlineTracksById = updatedOnlineMap,
                        currentTrackId = resolved.track.id,
                        positionSeconds = 0,
                        durationSeconds = resolved.track.durationSeconds,
                        isPlaying = true,
                        queueIds = activeQueue.map { it.id }
                    )
                    _onlineState.value = _onlineState.value.copy(
                        loadingTrackId = null,
                        errorMessage = null
                    )
                    onReady?.invoke()

                    // Pre-resolve the next tracks in the online queue so background transitions stay seamless.
                    val startIdx = activeQueue.indexOfFirst { it.id == track.id }.coerceAtLeast(0)
                    val upcoming = activeQueue.drop(startIdx + 1).take(3)
                    if (upcoming.isNotEmpty() && controller != null) {
                        preloadUpcomingOnlineTracks(upcoming, wifiOnly)
                    }
                }
            }
        }
    }

    private fun preloadUpcomingOnlineTracks(upcoming: List<Track>, wifiOnly: Boolean) {
        val app = getApplication<Application>()
        onlinePreloadJob = viewModelScope.launch {
            for (next in upcoming) {
                if (!isActive) break
                val outcome = YouTubeAudioSource.resolveAudioStream(app, next, wifiOnly)
                if (outcome is YouTubeAudioSource.Outcome.Success) {
                    val resolved = outcome.value
                    val playable = resolved.track.copy(
                        contentUri = resolved.streamUrl,
                        mimeType = resolved.mimeType.orEmpty()
                    )
                    val item = playable.toMediaItemOrNull() ?: continue
                    val controller = mediaController ?: break
                    try {
                        controller.addMediaItem(item)
                        _playbackState.value = _playbackState.value.copy(
                            onlineTracksById = _playbackState.value.onlineTracksById +
                                (resolved.track.id to resolved.track)
                        )
                    } catch (e: Exception) {
                        Log.w("ShurViewModel", "Failed to append queued online item", e)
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

        val metadataBuilder = MediaMetadata.Builder()
            .setTitle(title)
            .setArtist(artist)
            .setAlbumTitle(album)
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

    override fun onCleared() {
        analysisJob?.cancel()
        volumeFadeJob?.cancel()
        identifyJob?.cancel()
        testTrialJob?.cancel()
        onlineSearchJob?.cancel()
        onlinePlayJob?.cancel()
        onlinePreloadJob?.cancel()
        mediaController?.volume = 1f
        mediaController?.removeListener(playerListener)
        controllerFuture?.let { MediaController.releaseFuture(it) }
        mediaController = null
        controllerFuture = null
        super.onCleared()
    }
}
