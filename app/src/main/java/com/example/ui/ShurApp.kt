package com.example.ui

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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
import com.example.ui.screens.MyStatsScreen
import com.example.ui.screens.NowPlayingScreen
import com.example.ui.screens.OnlineScreen
import com.example.ui.screens.RecognitionTestScreen
import com.example.ui.screens.ThemesScreen
import com.example.ui.theme.ShurDesign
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

    val themeState by viewModel.themeState.collectAsStateWithLifecycle()
    val playbackState by viewModel.playbackState.collectAsStateWithLifecycle()
    val focusTimerState by viewModel.focusTimerState.collectAsStateWithLifecycle()
    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
    val libraryTab by viewModel.libraryTab.collectAsStateWithLifecycle()
    val identifyState by viewModel.identifyState.collectAsStateWithLifecycle()
    val audioFeatures by viewModel.audioFeatures.collectAsStateWithLifecycle()
    val analysisProgress by viewModel.analysisProgress.collectAsStateWithLifecycle()
    val recognitionTrials by viewModel.recognitionTrials.collectAsStateWithLifecycle()
    val testRunState by viewModel.testRunState.collectAsStateWithLifecycle()
    val onlineState by viewModel.onlineState.collectAsStateWithLifecycle()
    val myStatsSummary by viewModel.myStatsSummary.collectAsStateWithLifecycle()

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

    val navigateToTab: (ShurDestination) -> Unit = { destination ->
        navController.navigate(destination.route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    val openNowPlaying: () -> Unit = {
        navController.navigate(ROUTE_NOW_PLAYING) {
            launchSingleTop = true
        }
    }

    val openRecognitionTest: () -> Unit = {
        navController.navigate(ROUTE_RECOGNITION_TEST) {
            launchSingleTop = true
        }
    }

    val openMyStats: () -> Unit = {
        navController.navigate(ROUTE_MY_STATS) {
            launchSingleTop = true
        }
    }

    val colors = ShurDesign.colors
    val isFullScreenRoute = currentRoute == ROUTE_NOW_PLAYING ||
        currentRoute == ROUTE_RECOGNITION_TEST ||
        currentRoute == ROUTE_MY_STATS
    val currentTrack = playbackState.currentTrack

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(colors.surface)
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
                containerColor = colors.surface,
                contentWindowInsets = WindowInsets(0, 0, 0, 0),
                snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
                bottomBar = {
                    if (!isFullScreenRoute && !useRail) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(colors.surface)
                        ) {
                            if (currentTrack != null) {
                                ShurMiniPlayer(
                                    track = currentTrack,
                                    isPlaying = playbackState.isPlaying,
                                    onOpenNowPlaying = openNowPlaying,
                                    onTogglePlayPause = viewModel::togglePlayPause,
                                    onNext = viewModel::nextTrack
                                )
                            }
                            ShurBottomNav(
                                currentRoute = currentRoute,
                                onNavigate = navigateToTab
                            )
                        }
                    } else if (!isFullScreenRoute && currentTrack != null) {
                        Box(
                            modifier = Modifier.fillMaxWidth(),
                            contentAlignment = Alignment.Center
                        ) {
                            ShurMiniPlayer(
                                track = currentTrack,
                                isPlaying = playbackState.isPlaying,
                                onOpenNowPlaying = openNowPlaying,
                                onTogglePlayPause = viewModel::togglePlayPause,
                                onNext = viewModel::nextTrack,
                                modifier = Modifier.widthIn(max = 600.dp)
                            )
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
                                onSearchQueryChange = viewModel::updateSearchQuery,
                                onTabSelected = viewModel::selectLibraryTab,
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
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .windowInsetsPadding(WindowInsets.statusBars),
                            contentAlignment = Alignment.TopCenter
                        ) {
                            OnlineScreen(
                                state = onlineState,
                                currentTrackId = playbackState.currentTrackId,
                                onQueryChange = viewModel::updateOnlineQuery,
                                onSearch = viewModel::searchOnlineSongs,
                                onToggleWifiOnly = viewModel::toggleOnlineWifiOnly,
                                onToggleAutoplay = viewModel::toggleOnlineAutoplay,
                                onPlayTrack = { track ->
                                    if (track.id == playbackState.currentTrackId) {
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
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .windowInsetsPadding(WindowInsets.statusBars),
                            contentAlignment = Alignment.TopCenter
                        ) {
                            val playlistOptions = remember(playbackState.library, playbackState.calmQueueIds) {
                                viewModel.currentFocusPlaylistOptions()
                            }
                            val recentDays = remember(focusTimerState.dailyFocusSeconds) {
                                viewModel.recentFocusDayEntries()
                            }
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
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .windowInsetsPadding(WindowInsets.statusBars),
                            contentAlignment = Alignment.TopCenter
                        ) {
                            ThemesScreen(
                                themeState = themeState,
                                onSelectTheme = viewModel::selectTheme,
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
                        NowPlayingScreen(
                            playbackState = playbackState,
                            focusTimerState = focusTimerState,
                            currentTrackFeatures = playbackState.currentTrackId?.let { audioFeatures[it] },
                            onCollapse = { navController.popBackStack() },
                            onOpenFocus = {
                                navController.popBackStack()
                                navigateToTab(ShurDestination.FOCUS)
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
                            onToggleBookmark = viewModel::toggleCalmQueue,
                            onPlaySimilar = viewModel::playSimilar,
                            onPlayCalmQueue = { viewModel.playCalmQueue() },
                            onSelectQueueTrack = { id -> viewModel.playCalmQueue(startTrackId = id) },
                            onRemoveQueueTrack = viewModel::removeFromCalmQueue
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
                        RecognitionTestScreen(
                            library = playbackState.library,
                            trials = recognitionTrials,
                            runState = testRunState,
                            hasMicPermission = viewModel::hasMicPermission,
                            onBack = { navController.popBackStack() },
                            onSelectCorrectTrack = viewModel::selectTestCorrectTrack,
                            onSelectNoiseLevel = viewModel::selectTestNoiseLevel,
                            onSelectClipLength = viewModel::selectTestClipLength,
                            onToggleRecordTrial = viewModel::toggleRecognitionTrialRecording,
                            onMicPermissionDenied = viewModel::onTestMicPermissionDenied,
                            onDeleteTrial = viewModel::deleteRecognitionTrial,
                            onClearTrials = viewModel::clearRecognitionTrials,
                            onExportCsv = { uri ->
                                coroutineScope.launch {
                                    val ok = viewModel.exportRecognitionTrialsCsv(uri)
                                    snackbarHostState.showSnackbar(
                                        if (ok) csvExportedMsg else csvExportFailedMsg
                                    )
                                }
                            }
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
                        MyStatsScreen(
                            summary = myStatsSummary,
                            onBack = { navController.popBackStack() },
                            onExportCsv = { uri ->
                                coroutineScope.launch {
                                    val ok = viewModel.exportMyStatsCsv(uri)
                                    snackbarHostState.showSnackbar(
                                        if (ok) statsExportedMsg else statsExportFailedMsg
                                    )
                                }
                            },
                            onClearStats = viewModel::clearMyStats
                        )
                    }
                }
            }
        }
    }
}
