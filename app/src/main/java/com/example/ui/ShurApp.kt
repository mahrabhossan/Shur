package com.example.ui

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.SystemClock
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.R
import com.example.ui.components.ROUTE_LYRICS
import com.example.ui.components.ROUTE_MY_STATS
import com.example.ui.components.ROUTE_NOW_PLAYING
import com.example.ui.components.ROUTE_RECOGNITION_TEST
import com.example.ui.components.ShurBottomNav
import com.example.ui.components.ShurDestination
import com.example.ui.components.ShurMiniPlayer
import com.example.ui.components.ShurNavigationRail
import com.example.ui.screens.FocusScreen
import com.example.ui.screens.IdentifyScreen
import com.example.ui.screens.LibraryScreen
import com.example.ui.screens.LyricsScreen
import com.example.ui.screens.MyStatsScreen
import com.example.ui.screens.NowPlayingScreen
import com.example.ui.screens.OnlineScreen
import com.example.ui.screens.RecognitionTestScreen
import com.example.ui.screens.ThemesScreen
import com.example.ui.theme.ShurDesign
import com.example.ui.theme.shurScreenBackground
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

@Composable
fun ShurApp(
    viewModel: ShurViewModel,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: ShurDestination.LIBRARY.route

    // Root collects only the minimal mini-player state so 500ms progress or off-screen
    // state updates never recompose the app chrome or sibling routes.
    val miniPlayer by viewModel.miniPlayerState.collectAsStateWithLifecycle()
    var lastMiniTrack by remember { mutableStateOf(miniPlayer.currentTrack) }
    if (miniPlayer.currentTrack != null) {
        lastMiniTrack = miniPlayer.currentTrack
    }

    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()
    val addedToQueueMsg = stringResource(R.string.identify_added_snackbar)
    val customThemeSavedMsg = stringResource(R.string.themes_custom_applied)
    val playbackErrorMsg = stringResource(R.string.playback_error_snackbar)
    val calmQueueStartedMsg = stringResource(R.string.library_calm_queue_snackbar)
    val csvExportedMsg = stringResource(R.string.test_export_success)
    val csvExportFailedMsg = stringResource(R.string.test_export_failed)
    val statsExportedMsg = stringResource(R.string.stats_export_success)
    val statsExportFailedMsg = stringResource(R.string.stats_export_failed)

    var askedNotificationPermission by rememberSaveable { mutableStateOf(false) }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { /* Optional notification permission for playback controls on API 33+ */ }

    val audioPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        viewModel.onAudioPermissionResult(granted)
        if (granted && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !askedNotificationPermission) {
            val hasNotif = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!hasNotif) {
                askedNotificationPermission = true
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            !askedNotificationPermission &&
            viewModel.hasAudioPermission()
        ) {
            val hasNotif = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!hasNotif) {
                askedNotificationPermission = true
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_START || event == Lifecycle.Event.ON_RESUME) {
                viewModel.ensureMediaControllerConnected()
            }
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.checkAndScanLibrary()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(viewModel) {
        launch {
            viewModel.playbackErrors.collect { errorMessage ->
                snackbarHostState.showSnackbar(errorMessage ?: playbackErrorMsg)
            }
        }
        launch {
            viewModel.playbackMessages.collect { message ->
                snackbarHostState.showSnackbar(message)
            }
        }
    }

    val openAppSettings: () -> Unit = {
        val intent = Intent(
            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
            Uri.fromParts("package", context.packageName, null)
        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
    }

    var lastNavElapsedMs by remember { mutableLongStateOf(0L) }
    val canNavigateNow: () -> Boolean = {
        val now = SystemClock.elapsedRealtime()
        val isStarted = lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)
        if (isStarted && now - lastNavElapsedMs >= 260L) {
            lastNavElapsedMs = now
            true
        } else {
            false
        }
    }

    val navigateToTab: (ShurDestination) -> Unit = { destination ->
        if (currentRoute != destination.route && canNavigateNow()) {
            navController.navigate(destination.route) {
                popUpTo(navController.graph.findStartDestination().id) {
                    saveState = true
                }
                launchSingleTop = true
                restoreState = true
            }
        }
    }

    val openNowPlaying: () -> Unit = {
        if (currentRoute != ROUTE_NOW_PLAYING && canNavigateNow()) {
            navController.navigate(ROUTE_NOW_PLAYING) {
                launchSingleTop = true
            }
        }
    }

    val openRecognitionTest: () -> Unit = {
        if (currentRoute != ROUTE_RECOGNITION_TEST && canNavigateNow()) {
            navController.navigate(ROUTE_RECOGNITION_TEST) {
                launchSingleTop = true
            }
        }
    }

    val openMyStats: () -> Unit = {
        if (currentRoute != ROUTE_MY_STATS && canNavigateNow()) {
            navController.navigate(ROUTE_MY_STATS) {
                launchSingleTop = true
            }
        }
    }

    val openLyrics: () -> Unit = {
        if (currentRoute != ROUTE_LYRICS && canNavigateNow()) {
            navController.navigate(ROUTE_LYRICS) {
                launchSingleTop = true
            }
        }
    }

    val safePopBackStack: () -> Unit = {
        if (canNavigateNow()) {
            navController.popBackStack()
        }
    }

    val colors = ShurDesign.colors
    val isFullScreenRoute = currentRoute == ROUTE_NOW_PLAYING ||
        currentRoute == ROUTE_LYRICS ||
        currentRoute == ROUTE_RECOGNITION_TEST ||
        currentRoute == ROUTE_MY_STATS

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .shurScreenBackground()
    ) {
        val useRail = maxWidth >= 600.dp && !isFullScreenRoute

        Row(modifier = Modifier.fillMaxSize()) {
            if (useRail) {
                ShurNavigationRail(
                    currentRoute = currentRoute,
                    onNavigate = navigateToTab,
                    modifier = Modifier.fillMaxHeight()
                )
            }

            Scaffold(
                modifier = Modifier.weight(1f),
                containerColor = Color.Transparent,
                contentWindowInsets = WindowInsets(0, 0, 0, 0),
                snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
                bottomBar = {
                    if (!isFullScreenRoute && !useRail) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(Color.Transparent)
                        ) {
                            AnimatedVisibility(
                                visible = miniPlayer.currentTrack != null,
                                enter = slideInVertically(tween(180)) { it / 2 } + fadeIn(tween(180)),
                                exit = slideOutVertically(tween(140)) { it / 2 } + fadeOut(tween(140))
                            ) {
                                lastMiniTrack?.let { activeTrack ->
                                    ShurMiniPlayer(
                                        track = activeTrack,
                                        isPlaying = miniPlayer.isPlaying,
                                        isBuffering = miniPlayer.isBuffering,
                                        onOpenNowPlaying = openNowPlaying,
                                        onTogglePlayPause = viewModel::togglePlayPause,
                                        onNext = viewModel::nextTrack
                                    )
                                }
                            }
                            ShurBottomNav(
                                currentRoute = currentRoute,
                                onNavigate = navigateToTab
                            )
                        }
                    } else if (!isFullScreenRoute) {
                        Box(
                            modifier = Modifier.fillMaxWidth(),
                            contentAlignment = Alignment.Center
                        ) {
                            androidx.compose.animation.AnimatedVisibility(
                                visible = miniPlayer.currentTrack != null,
                                enter = slideInVertically(tween(180)) { it / 2 } + fadeIn(tween(180)),
                                exit = slideOutVertically(tween(140)) { it / 2 } + fadeOut(tween(140))
                            ) {
                                lastMiniTrack?.let { activeTrack ->
                                    ShurMiniPlayer(
                                        track = activeTrack,
                                        isPlaying = miniPlayer.isPlaying,
                                        isBuffering = miniPlayer.isBuffering,
                                        onOpenNowPlaying = openNowPlaying,
                                        onTogglePlayPause = viewModel::togglePlayPause,
                                        onNext = viewModel::nextTrack,
                                        modifier = Modifier.widthIn(max = 600.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            ) { innerPadding ->
                NavHost(
                    navController = navController,
                    startDestination = ShurDestination.LIBRARY.route,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                    enterTransition = { fadeIn(animationSpec = tween(180)) },
                    exitTransition = { fadeOut(animationSpec = tween(120)) }
                ) {
                    composable(ShurDestination.LIBRARY.route) {
                        val playbackState by viewModel.playbackState.collectAsStateWithLifecycle()
                        val libraryCatalog by viewModel.libraryCatalogState.collectAsStateWithLifecycle()
                        val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
                        val libraryTab by viewModel.libraryTab.collectAsStateWithLifecycle()
                        val librarySort by viewModel.librarySort.collectAsStateWithLifecycle()
                        val playlists by viewModel.playlists.collectAsStateWithLifecycle()
                        val savedTracks by viewModel.savedTracks.collectAsStateWithLifecycle()
                        val onlineResults by remember(viewModel) {
                            viewModel.onlineState.map { it.results }.distinctUntilChanged()
                        }.collectAsStateWithLifecycle(initialValue = viewModel.onlineState.value.results)
                        val audioFeatures by viewModel.audioFeatures.collectAsStateWithLifecycle()
                        val analysisProgress by viewModel.analysisProgress.collectAsStateWithLifecycle()

                        val savedOnlineTracks = remember(savedTracks, onlineResults) {
                            val combined = LinkedHashMap<String, com.example.core.model.Track>()
                            savedTracks.forEach { if (com.example.online.YouTubeAudioSource.isYouTubeTrack(it.id)) combined[it.id] = it }
                            onlineResults.forEach { if (com.example.online.YouTubeAudioSource.isYouTubeTrack(it.id)) combined.putIfAbsent(it.id, it) }
                            combined.values.toList()
                        }

                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .windowInsetsPadding(WindowInsets.statusBars),
                            contentAlignment = Alignment.TopCenter
                        ) {
                            LibraryScreen(
                                tracks = playbackState.library,
                                loadState = playbackState.loadState,
                                currentTrackId = playbackState.currentTrackId,
                                searchQuery = searchQuery,
                                selectedTab = libraryTab,
                                audioFeatures = audioFeatures,
                                analysisProgress = analysisProgress,
                                catalog = libraryCatalog,
                                sortConfig = librarySort,
                                playlists = playlists,
                                savedOnlineTracks = savedOnlineTracks,
                                onSearchQueryChange = viewModel::updateSearchQuery,
                                onTabSelected = viewModel::selectLibraryTab,
                                onSelectSortOption = viewModel::setLibrarySortOption,
                                onSelectSortDirection = viewModel::setLibrarySortDirection,
                                onCreatePlaylist = viewModel::createPlaylist,
                                onRenamePlaylist = viewModel::renamePlaylist,
                                onDeletePlaylist = viewModel::deletePlaylist,
                                onAddTrackToPlaylist = viewModel::addTrackToPlaylist,
                                onRemoveTrackFromPlaylist = viewModel::removeTrackFromPlaylist,
                                onMoveTrackInPlaylist = viewModel::moveTrackInPlaylist,
                                onPlayPlaylist = { playlist, startIndex, shuffle ->
                                    viewModel.playPlaylist(
                                        playlist = playlist,
                                        startIndex = startIndex,
                                        shuffle = shuffle,
                                        onReady = openNowPlaying
                                    )
                                },
                                onTrackClick = { track, queueContext ->
                                    if (track.id == playbackState.currentTrackId) {
                                        openNowPlaying()
                                    } else {
                                        viewModel.playTrack(track.id, queueOverride = queueContext)
                                    }
                                },
                                onShuffleAll = {
                                    viewModel.shuffleAll()
                                    openNowPlaying()
                                },
                                onPlayCalmQueue = {
                                    viewModel.buildAndPlayAutoCalmQueue(startPlayback = true)
                                    openNowPlaying()
                                    coroutineScope.launch {
                                        snackbarHostState.showSnackbar(calmQueueStartedMsg)
                                    }
                                },
                                onRequestPermission = {
                                    audioPermissionLauncher.launch(requiredAudioPermission())
                                },
                                onOpenSettings = openAppSettings,
                                onRescan = viewModel::scanLibrary,
                                onOpenStats = openMyStats,
                                modifier = Modifier.widthIn(max = 640.dp)
                            )
                        }
                    }

                    composable(ShurDestination.ONLINE.route) {
                        val onlineState by viewModel.onlineState.collectAsStateWithLifecycle()
                        val playlists by viewModel.playlists.collectAsStateWithLifecycle()
                        val favoriteTrackIds by viewModel.favoriteTrackIds.collectAsStateWithLifecycle()
                        val currentTrackId by remember(viewModel) {
                            viewModel.playbackState.map { it.currentTrackId }.distinctUntilChanged()
                        }.collectAsStateWithLifecycle(initialValue = viewModel.playbackState.value.currentTrackId)

                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .windowInsetsPadding(WindowInsets.statusBars),
                            contentAlignment = Alignment.TopCenter
                        ) {
                            OnlineScreen(
                                state = onlineState,
                                currentTrackId = currentTrackId,
                                playlists = playlists,
                                favoriteTrackIds = favoriteTrackIds,
                                onQueryChange = viewModel::updateOnlineQuery,
                                onSearch = viewModel::searchOnlineSongs,
                                onSelectSuggestion = viewModel::selectOnlineSuggestion,
                                onToggleWifiOnly = viewModel::toggleOnlineWifiOnly,
                                onToggleAutoplay = viewModel::toggleOnlineAutoplay,
                                onToggleFavorite = viewModel::toggleFavorite,
                                onAddToPlaylist = viewModel::addTrackToPlaylist,
                                onCreatePlaylist = viewModel::createPlaylist,
                                onPlayTrack = { track ->
                                    if (track.id == currentTrackId) {
                                        openNowPlaying()
                                    } else {
                                        viewModel.playOnlineTrack(track)
                                    }
                                },
                                onToggleQueue = viewModel::toggleOnlineQueue,
                                onPlayQueue = {
                                    viewModel.playOnlineQueue()
                                },
                                onClearQueue = viewModel::clearOnlineQueue,
                                onDismissError = viewModel::dismissOnlineError,
                                modifier = Modifier.widthIn(max = 640.dp)
                            )
                        }
                    }

                    composable(ShurDestination.FOCUS.route) {
                        val focusTimerState by viewModel.focusTimerState.collectAsStateWithLifecycle()
                        val playbackState by viewModel.playbackState.collectAsStateWithLifecycle()
                        val playlistOptions by viewModel.focusPlaylistOptions.collectAsStateWithLifecycle()
                        val recentDays by viewModel.recentFocusDays.collectAsStateWithLifecycle()

                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .windowInsetsPadding(WindowInsets.statusBars),
                            contentAlignment = Alignment.TopCenter
                        ) {
                            FocusScreen(
                                timerState = focusTimerState,
                                calmQueue = playbackState.calmQueueTracks,
                                calmQueueTotalSeconds = playbackState.calmQueueTotalSeconds,
                                playlistOptions = playlistOptions,
                                recentDays = recentDays,
                                onSelectPreset = viewModel::selectTimerPreset,
                                onUpdateCustomFocusMinutes = viewModel::updateCustomFocusMinutes,
                                onUpdateCustomBreakMinutes = viewModel::updateCustomBreakMinutes,
                                onSelectBreakAudioMode = viewModel::setBreakAudioMode,
                                onSelectFocusPlaylist = viewModel::selectFocusPlaylist,
                                onSwitchPhase = viewModel::switchTimerPhase,
                                onToggleRunning = viewModel::toggleTimerRunning,
                                onReset = viewModel::resetTimer,
                                onPlayCalmQueue = {
                                    viewModel.playCalmQueue()
                                    openNowPlaying()
                                },
                                onAutoFillCalmQueue = {
                                    viewModel.buildAndPlayAutoCalmQueue(startPlayback = false)
                                },
                                onTrackClick = { track ->
                                    viewModel.playCalmQueue(startTrackId = track.id)
                                    openNowPlaying()
                                },
                                onOpenStats = openMyStats,
                                modifier = Modifier.widthIn(max = 640.dp)
                            )
                        }
                    }

                    composable(ShurDestination.IDENTIFY.route) {
                        val identifyState by viewModel.identifyState.collectAsStateWithLifecycle()

                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .windowInsetsPadding(WindowInsets.statusBars),
                            contentAlignment = Alignment.TopCenter
                        ) {
                            IdentifyScreen(
                                identifyState = identifyState,
                                hasMicPermission = viewModel::hasMicPermission,
                                onToggleListening = viewModel::toggleListening,
                                onMicPermissionDenied = viewModel::onMicPermissionDenied,
                                onPlayNow = { track ->
                                    viewModel.playTrack(track.id)
                                    openNowPlaying()
                                },
                                onAddToCalmQueue = { track ->
                                    viewModel.addToCalmQueue(track.id)
                                    coroutineScope.launch {
                                        snackbarHostState.showSnackbar(addedToQueueMsg)
                                    }
                                },
                                onOpenTestScreen = openRecognitionTest,
                                modifier = Modifier.widthIn(max = 640.dp)
                            )
                        }
                    }

                    composable(ShurDestination.THEMES.route) {
                        val themeState by viewModel.themeState.collectAsStateWithLifecycle()

                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .windowInsetsPadding(WindowInsets.statusBars),
                            contentAlignment = Alignment.TopCenter
                        ) {
                            ThemesScreen(
                                themeState = themeState,
                                onSelectStyle = viewModel::selectStyle,
                                onSelectPreset = viewModel::selectPreset,
                                onGenerateCustomTheme = viewModel::generateCustomThemeWithGemini,
                                onSavePreviewedTheme = {
                                    viewModel.savePreviewedCustomTheme()
                                    coroutineScope.launch {
                                        snackbarHostState.showSnackbar(customThemeSavedMsg)
                                    }
                                },
                                onDiscardPreviewedTheme = viewModel::discardPreviewedTheme,
                                onSelectSavedCustomTheme = viewModel::selectSavedCustomTheme,
                                onDeleteSavedCustomTheme = viewModel::deleteSavedCustomTheme,
                                modifier = Modifier.widthIn(max = 640.dp)
                            )
                        }
                    }

                    composable(
                        route = ROUTE_NOW_PLAYING,
                        enterTransition = {
                            slideIntoContainer(
                                towards = AnimatedContentTransitionScope.SlideDirection.Up,
                                animationSpec = tween(240)
                            ) + fadeIn(animationSpec = tween(180))
                        },
                        exitTransition = {
                            slideOutOfContainer(
                                towards = AnimatedContentTransitionScope.SlideDirection.Down,
                                animationSpec = tween(200)
                            ) + fadeOut(animationSpec = tween(150))
                        }
                    ) {
                        val playbackState by viewModel.playbackState.collectAsStateWithLifecycle()
                        val playbackProgress by viewModel.playbackProgress.collectAsStateWithLifecycle()
                        val focusTimerState by viewModel.focusTimerState.collectAsStateWithLifecycle()
                        val audioFeatures by viewModel.audioFeatures.collectAsStateWithLifecycle()
                        val playlists by viewModel.playlists.collectAsStateWithLifecycle()
                        val favoriteTrackIds by viewModel.favoriteTrackIds.collectAsStateWithLifecycle()

                        NowPlayingScreen(
                            playbackState = playbackState,
                            playbackProgress = playbackProgress,
                            focusTimerState = focusTimerState,
                            currentTrackFeatures = playbackState.currentTrackId?.let { audioFeatures[it] },
                            isFavorite = playbackState.currentTrackId != null && playbackState.currentTrackId in favoriteTrackIds,
                            playlists = playlists,
                            onAddToPlaylist = viewModel::addTrackToPlaylist,
                            onCreatePlaylist = viewModel::createPlaylist,
                            onCollapse = safePopBackStack,
                            onOpenFocus = {
                                if (canNavigateNow()) {
                                    navController.popBackStack()
                                    navController.navigate(ShurDestination.FOCUS.route) {
                                        popUpTo(navController.graph.findStartDestination().id) {
                                            saveState = true
                                        }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                }
                            },
                            onTogglePlayPause = viewModel::togglePlayPause,
                            onPrevious = viewModel::previousTrack,
                            onNext = viewModel::nextTrack,
                            onSeekToFraction = viewModel::seekToFraction,
                            onToggleShuffle = viewModel::toggleShuffle,
                            onCycleRepeat = viewModel::cycleRepeat,
                            onSetPlaybackSpeed = viewModel::setPlaybackSpeed,
                            onStartSleepTimerMinutes = viewModel::startSleepTimerMinutes,
                            onStartSleepTimerEndOfSong = viewModel::startSleepTimerEndOfSong,
                            onCancelSleepTimer = viewModel::cancelSleepTimer,
                            onToggleBookmark = viewModel::toggleFavoriteById,
                            onPlaySimilar = viewModel::playSimilar,
                            onPlayCalmQueue = { viewModel.playCalmQueue() },
                            onSelectQueueTrack = { id -> viewModel.playCalmQueue(startTrackId = id) },
                            onRemoveQueueTrack = viewModel::removeFromCalmQueue,
                            onOpenLyrics = openLyrics
                        )
                    }

                    composable(
                        route = ROUTE_LYRICS,
                        enterTransition = {
                            slideIntoContainer(
                                towards = AnimatedContentTransitionScope.SlideDirection.Up,
                                animationSpec = tween(240)
                            ) + fadeIn(animationSpec = tween(180))
                        },
                        exitTransition = {
                            slideOutOfContainer(
                                towards = AnimatedContentTransitionScope.SlideDirection.Down,
                                animationSpec = tween(200)
                            ) + fadeOut(animationSpec = tween(150))
                        }
                    ) {
                        val playbackState by viewModel.playbackState.collectAsStateWithLifecycle()
                        val playbackProgress by viewModel.playbackProgress.collectAsStateWithLifecycle()
                        val lyricsState by viewModel.lyricsState.collectAsStateWithLifecycle()

                        LaunchedEffect(playbackState.currentTrackId) {
                            viewModel.loadLyricsForCurrentTrack(forceRefresh = false)
                        }

                        LyricsScreen(
                            playbackState = playbackState,
                            playbackProgress = playbackProgress,
                            lyricsState = lyricsState,
                            currentPositionMsProvider = viewModel::currentPlaybackPositionMs,
                            onCollapse = safePopBackStack,
                            onTogglePlayPause = viewModel::togglePlayPause,
                            onPrevious = viewModel::previousTrack,
                            onNext = viewModel::nextTrack,
                            onSeekToMs = viewModel::seekToMs,
                            onRetry = { viewModel.loadLyricsForCurrentTrack(forceRefresh = true) },
                            onManualQueryChange = viewModel::updateManualLyricsQuery,
                            onManualSearch = viewModel::searchLyricsManually,
                            onSelectCandidate = viewModel::selectLyricsCandidate,
                            onAdjustOffset = viewModel::adjustLyricsOffset,
                            onResetOffset = viewModel::resetLyricsOffset
                        )
                    }

                    composable(
                        route = ROUTE_RECOGNITION_TEST,
                        enterTransition = {
                            slideIntoContainer(
                                towards = AnimatedContentTransitionScope.SlideDirection.Left,
                                animationSpec = tween(220)
                            ) + fadeIn(animationSpec = tween(160))
                        },
                        exitTransition = {
                            slideOutOfContainer(
                                towards = AnimatedContentTransitionScope.SlideDirection.Right,
                                animationSpec = tween(200)
                            ) + fadeOut(animationSpec = tween(140))
                        }
                    ) {
                        val library by remember(viewModel) {
                            viewModel.playbackState.map { it.library }.distinctUntilChanged()
                        }.collectAsStateWithLifecycle(initialValue = viewModel.playbackState.value.library)
                        val recognitionTrials by viewModel.recognitionTrials.collectAsStateWithLifecycle()
                        val testRunState by viewModel.testRunState.collectAsStateWithLifecycle()
                        var isExportingCsv by remember { mutableStateOf(false) }

                        RecognitionTestScreen(
                            library = library,
                            trials = recognitionTrials,
                            runState = testRunState,
                            hasMicPermission = viewModel::hasMicPermission,
                            onBack = safePopBackStack,
                            onSelectCorrectTrack = viewModel::selectTestCorrectTrack,
                            onSelectNoiseLevel = viewModel::selectTestNoiseLevel,
                            onSelectClipLength = viewModel::selectTestClipLength,
                            onToggleRecordTrial = viewModel::toggleRecognitionTrialRecording,
                            onMicPermissionDenied = viewModel::onTestMicPermissionDenied,
                            onDeleteTrial = viewModel::deleteRecognitionTrial,
                            onClearTrials = viewModel::clearRecognitionTrials,
                            onExportCsv = { uri ->
                                if (isExportingCsv) return@RecognitionTestScreen
                                coroutineScope.launch {
                                    isExportingCsv = true
                                    try {
                                        val ok = viewModel.exportRecognitionTrialsCsv(uri)
                                        snackbarHostState.showSnackbar(
                                            if (ok) csvExportedMsg else csvExportFailedMsg
                                        )
                                    } finally {
                                        isExportingCsv = false
                                    }
                                }
                            },
                            isExportingCsv = isExportingCsv
                        )
                    }

                    composable(
                        route = ROUTE_MY_STATS,
                        enterTransition = {
                            slideIntoContainer(
                                towards = AnimatedContentTransitionScope.SlideDirection.Left,
                                animationSpec = tween(220)
                            ) + fadeIn(animationSpec = tween(160))
                        },
                        exitTransition = {
                            slideOutOfContainer(
                                towards = AnimatedContentTransitionScope.SlideDirection.Right,
                                animationSpec = tween(200)
                            ) + fadeOut(animationSpec = tween(140))
                        }
                    ) {
                        val myStatsSummary by viewModel.myStatsSummary.collectAsStateWithLifecycle()
                        var isExportingCsv by remember { mutableStateOf(false) }

                        MyStatsScreen(
                            summary = myStatsSummary,
                            onBack = safePopBackStack,
                            onExportCsv = { uri ->
                                if (isExportingCsv) return@MyStatsScreen
                                coroutineScope.launch {
                                    isExportingCsv = true
                                    try {
                                        val ok = viewModel.exportMyStatsCsv(uri)
                                        snackbarHostState.showSnackbar(
                                            if (ok) statsExportedMsg else statsExportFailedMsg
                                        )
                                    } finally {
                                        isExportingCsv = false
                                    }
                                }
                            },
                            onClearStats = viewModel::clearMyStats,
                            isExportingCsv = isExportingCsv
                        )
                    }
                }
            }
        }
    }
}
