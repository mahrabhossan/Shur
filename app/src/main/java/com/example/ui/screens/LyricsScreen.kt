package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.DragInteraction
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SearchOff
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import android.os.SystemClock
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.R
import com.example.core.model.Track
import com.example.core.state.LyricLine
import com.example.core.state.LyricsCandidate
import com.example.core.state.LyricsEngine
import com.example.core.state.LyricsLoadStatus
import com.example.core.state.LyricsUiState
import com.example.core.state.PlaybackProgressState
import com.example.core.state.PlaybackState
import com.example.core.state.TimeFormatter
import com.example.ui.components.rememberThrottledAction
import com.example.ui.theme.NotoSansBengaliFamily
import com.example.ui.theme.ShurDesign
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive

@Composable
fun LyricsScreen(
    playbackState: PlaybackState,
    playbackProgress: PlaybackProgressState,
    lyricsState: LyricsUiState,
    currentPositionMsProvider: () -> Long,
    onCollapse: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onSeekToMs: (Long) -> Unit,
    onRetry: () -> Unit,
    onManualQueryChange: (String) -> Unit,
    onManualSearch: (String) -> Unit,
    onSelectCandidate: (LyricsCandidate) -> Unit,
    onAdjustOffset: (Long) -> Unit,
    onResetOffset: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onCollapse)

    val colors = ShurDesign.colors
    val type = ShurDesign.type
    val track = playbackState.currentTrack
    var showSearchSheet by remember { mutableStateOf(false) }

    val lifecycleOwner = LocalLifecycleOwner.current
    var resumeTick by remember { mutableIntStateOf(0) }
    var pendingSeekTargetMs by remember(track?.id) { mutableLongStateOf(-1L) }
    var pendingSeekUntilMs by remember(track?.id) { mutableLongStateOf(0L) }

    // High-frequency local position clock (~200ms) active whenever LyricsScreen is visible
    // in the foreground — runs even when paused so external seeks, speed changes, song changes,
    // and app resume immediately update the highlighted lyric line.
    var livePositionMs by remember(track?.id) {
        mutableLongStateOf(currentPositionMsProvider())
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                livePositionMs = currentPositionMsProvider()
                resumeTick++
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(
        lifecycleOwner,
        track?.id,
        playbackState.isPlaying,
        playbackState.playbackSpeed
    ) {
        lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (isActive) {
                val playerPos = currentPositionMsProvider()
                val nowMs = SystemClock.elapsedRealtime()
                livePositionMs = if (pendingSeekTargetMs >= 0L && nowMs < pendingSeekUntilMs) {
                    if (kotlin.math.abs(playerPos - pendingSeekTargetMs) <= 600L) {
                        pendingSeekTargetMs = -1L
                        playerPos
                    } else {
                        pendingSeekTargetMs
                    }
                } else {
                    pendingSeekTargetMs = -1L
                    playerPos
                }
                delay(200L)
            }
        }
    }

    val safeCollapse = rememberThrottledAction(cooldownMs = 300L, onAction = onCollapse)
    val safePrev = rememberThrottledAction(cooldownMs = 260L, onAction = onPrevious)
    val safeNext = rememberThrottledAction(cooldownMs = 260L, onAction = onNext)
    val safeRetry = rememberThrottledAction(cooldownMs = 350L, onAction = onRetry)

    val topSafeInsets = WindowInsets.statusBars.union(
        WindowInsets.displayCutout.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)
    )
    val bottomSafeInsets = WindowInsets.navigationBars.union(
        WindowInsets.displayCutout.only(WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal)
    )

    val activeLineIndex by remember(lyricsState.syncedLines, lyricsState.offsetMs) {
        derivedStateOf {
            LyricsEngine.findActiveLineIndex(
                lines = lyricsState.syncedLines,
                positionMs = livePositionMs,
                offsetMs = lyricsState.offsetMs
            )
        }
    }

    val titleIsBangla = remember(track?.title) {
        track?.title?.let { LyricsEngine.containsBangla(it) } == true
    }
    val artistIsBangla = remember(track?.artist) {
        track?.artist?.let { LyricsEngine.containsBangla(it) } == true
    }
    val contentFontFamily = when {
        lyricsState.containsBangla -> NotoSansBengaliFamily
        ShurDesign.spec.flags.isDot -> type.bodyFamily
        else -> type.displayFamily
    }

    val durationMs = (playbackProgress.durationSeconds.takeIf { it > 0 }
        ?: track?.durationSeconds ?: 0) * 1_000L
    val progressFraction = if (durationMs > 0L) {
        (livePositionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
    } else {
        0f
    }

    val glowColor = colors.accent
    val darkScrimTop = Color(0xCC0D0E12)
    val darkScrimBottom = Color(0xEE090A0D)

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color(0xFF0E0F14))
    ) {
        // Blurred full-bleed cover art background
        BlurredArtworkBackground(
            albumArtUri = track?.albumArtUri,
            accentTint = colors.accent,
            scrimTop = darkScrimTop,
            scrimBottom = darkScrimBottom
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(topSafeInsets)
                .windowInsetsPadding(bottomSafeInsets),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Top bar: Back | Track title + artist | Manual search
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 640.dp)
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                LyricsOverlayCircleButton(
                    icon = Icons.Filled.KeyboardArrowDown,
                    contentDescription = stringResource(R.string.lyrics_back_desc),
                    onClick = safeCollapse,
                    testTag = "lyrics_back_button"
                )

                Column(
                    modifier = Modifier.weight(1f),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = track?.title ?: stringResource(R.string.now_playing_empty_title),
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontFamily = if (titleIsBangla) NotoSansBengaliFamily else type.bodyFamily,
                            fontWeight = FontWeight.Bold
                        ),
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center
                    )
                    if (track != null) {
                        Text(
                            text = track.artist,
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontFamily = if (artistIsBangla) NotoSansBengaliFamily else type.bodyFamily
                            ),
                            color = Color.White.copy(alpha = 0.70f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = TextAlign.Center
                        )
                    }
                }

                LyricsOverlayCircleButton(
                    icon = Icons.Filled.Search,
                    contentDescription = stringResource(R.string.lyrics_search_desc),
                    onClick = { showSearchSheet = true },
                    testTag = "lyrics_search_button"
                )
            }

            // Subtle offline / plain lyrics status badge row
            AnimatedVisibility(
                visible = lyricsState.status == LyricsLoadStatus.LOADED &&
                    (lyricsState.isFromCache || (!lyricsState.hasSynced && lyricsState.hasPlain)),
                enter = fadeIn(tween(180)),
                exit = fadeOut(tween(140))
            ) {
                Row(
                    modifier = Modifier
                        .padding(horizontal = 24.dp)
                        .padding(bottom = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (!lyricsState.hasSynced && lyricsState.hasPlain) {
                        StatusChip(
                            label = stringResource(R.string.lyrics_plain_badge),
                            testTag = "lyrics_not_synced_badge"
                        )
                    }
                    if (lyricsState.isFromCache) {
                        StatusChip(
                            label = stringResource(R.string.lyrics_cached_badge),
                            icon = Icons.Filled.CloudDone
                        )
                    }
                }
            }

            // Main lyrics viewport
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .widthIn(max = 640.dp)
            ) {
                when {
                    track == null -> {
                        LyricsMessageState(
                            icon = Icons.Filled.MusicNote,
                            title = stringResource(R.string.now_playing_empty_title),
                            body = stringResource(R.string.now_playing_empty_body),
                            accentColor = glowColor,
                            primaryActionLabel = null,
                            onPrimaryAction = null,
                            secondaryActionLabel = null,
                            onSecondaryAction = null
                        )
                    }

                    lyricsState.status == LyricsLoadStatus.LOADING -> {
                        Column(
                            modifier = Modifier.fillMaxSize(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(14.dp, Alignment.CenterVertically)
                        ) {
                            CircularProgressIndicator(
                                color = glowColor,
                                strokeWidth = 3.dp,
                                modifier = Modifier.size(34.dp)
                            )
                            Text(
                                text = stringResource(R.string.lyrics_loading),
                                style = MaterialTheme.typography.bodyMedium,
                                color = Color.White.copy(alpha = 0.78f)
                            )
                        }
                    }

                    lyricsState.status == LyricsLoadStatus.NOT_FOUND -> {
                        LyricsMessageState(
                            icon = Icons.Filled.SearchOff,
                            title = stringResource(R.string.lyrics_not_found_title),
                            body = stringResource(
                                R.string.lyrics_not_found_body,
                                lyricsState.cleanedQuery.ifBlank { track.title }
                            ),
                            accentColor = glowColor,
                            primaryActionLabel = stringResource(R.string.lyrics_search_manually),
                            onPrimaryAction = {
                                showSearchSheet = true
                                if (!lyricsState.hasSearchedManually && lyricsState.manualQuery.isNotBlank()) {
                                    onManualSearch(lyricsState.manualQuery)
                                }
                            },
                            secondaryActionLabel = stringResource(R.string.lyrics_retry),
                            onSecondaryAction = safeRetry,
                            primaryTestTag = "lyrics_manual_search_button"
                        )
                    }

                    lyricsState.status == LyricsLoadStatus.ERROR -> {
                        LyricsMessageState(
                            icon = Icons.Filled.SearchOff,
                            title = stringResource(R.string.lyrics_error_title),
                            body = stringResource(R.string.lyrics_error_body),
                            accentColor = glowColor,
                            primaryActionLabel = stringResource(R.string.lyrics_retry),
                            onPrimaryAction = safeRetry,
                            secondaryActionLabel = stringResource(R.string.lyrics_search_manually),
                            onSecondaryAction = { showSearchSheet = true },
                            primaryTestTag = "lyrics_retry_button"
                        )
                    }

                    lyricsState.hasSynced -> {
                        SyncedLyricsList(
                            trackId = track.id,
                            lines = lyricsState.syncedLines,
                            activeIndex = activeLineIndex,
                            resumeTick = resumeTick,
                            glowColor = glowColor,
                            defaultFontFamily = contentFontFamily,
                            onLineClick = { line ->
                                val targetMs = (line.timestampMs - lyricsState.offsetMs).coerceAtLeast(0L)
                                pendingSeekTargetMs = targetMs
                                pendingSeekUntilMs = SystemClock.elapsedRealtime() + 500L
                                livePositionMs = targetMs
                                onSeekToMs(targetMs)
                            }
                        )
                    }

                    lyricsState.hasPlain -> {
                        PlainLyricsView(
                            plainLyrics = lyricsState.plainLyrics.orEmpty(),
                            defaultFontFamily = contentFontFamily
                        )
                    }

                    lyricsState.isInstrumental -> {
                        LyricsMessageState(
                            icon = Icons.Filled.GraphicEq,
                            title = stringResource(R.string.lyrics_instrumental_title),
                            body = stringResource(R.string.lyrics_instrumental_body),
                            accentColor = glowColor,
                            primaryActionLabel = stringResource(R.string.lyrics_search_manually),
                            onPrimaryAction = { showSearchSheet = true },
                            secondaryActionLabel = null,
                            onSecondaryAction = null
                        )
                    }
                }
            }

            // Bottom Dock: Offset buttons (when synced) + slim progress + compact transport
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 640.dp)
                    .padding(horizontal = 24.dp)
                    .padding(top = 6.dp, bottom = 14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                if (lyricsState.status == LyricsLoadStatus.LOADED && lyricsState.hasSynced) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TimingOffsetButton(
                            label = stringResource(R.string.lyrics_offset_minus),
                            onClick = { onAdjustOffset(-LyricsEngine.OFFSET_STEP_MS) },
                            testTag = "lyrics_offset_minus"
                        )

                        Box(
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .clip(CircleShape)
                                .background(
                                    if (lyricsState.offsetMs != 0L) glowColor.copy(alpha = 0.24f)
                                    else Color.White.copy(alpha = 0.12f)
                                )
                                .border(
                                    1.dp,
                                    if (lyricsState.offsetMs != 0L) glowColor.copy(alpha = 0.65f)
                                    else Color.White.copy(alpha = 0.18f),
                                    CircleShape
                                )
                                .clickable(enabled = lyricsState.offsetMs != 0L, onClick = onResetOffset)
                                .padding(horizontal = 18.dp)
                                .testTag("lyrics_offset_reset"),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = LyricsEngine.formatOffset(lyricsState.offsetMs),
                                style = type.monoMedium.copy(fontWeight = FontWeight.Bold),
                                color = if (lyricsState.offsetMs != 0L) Color.White else Color.White.copy(alpha = 0.80f),
                                maxLines = 1
                            )
                        }

                        TimingOffsetButton(
                            label = stringResource(R.string.lyrics_offset_plus),
                            onClick = { onAdjustOffset(LyricsEngine.OFFSET_STEP_MS) },
                            testTag = "lyrics_offset_plus"
                        )
                    }
                }

                // Slim progress indicator + timecodes
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(3.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.18f))
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(progressFraction)
                                .height(3.dp)
                                .clip(CircleShape)
                                .background(glowColor)
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = TimeFormatter.formatDuration((livePositionMs / 1000L).toInt()),
                            style = type.monoMedium,
                            color = Color.White.copy(alpha = 0.64f)
                        )
                        Text(
                            text = TimeFormatter.formatDuration((durationMs / 1000L).toInt()),
                            style = type.monoMedium,
                            color = Color.White.copy(alpha = 0.64f)
                        )
                    }
                }

                // Compact transport row
                Row(
                    horizontalArrangement = Arrangement.spacedBy(24.dp, Alignment.CenterHorizontally),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = safePrev,
                        modifier = Modifier.testTag("lyrics_prev_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.SkipPrevious,
                            contentDescription = stringResource(R.string.now_playing_prev_desc),
                            tint = Color.White,
                            modifier = Modifier.size(30.dp)
                        )
                    }

                    Box(
                        modifier = Modifier
                            .size(60.dp)
                            .clip(CircleShape)
                            .background(glowColor)
                            .clickable(onClick = onTogglePlayPause)
                            .testTag("lyrics_play_pause_button"),
                        contentAlignment = Alignment.Center
                    ) {
                        AnimatedContent(
                            targetState = playbackState.isPlaying,
                            transitionSpec = {
                                fadeIn(tween(140)) togetherWith fadeOut(tween(110))
                            },
                            label = "lyrics_play_icon"
                        ) { playing ->
                            Icon(
                                imageVector = if (playing) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                                contentDescription = stringResource(
                                    if (playing) R.string.now_playing_pause_desc else R.string.now_playing_play_desc
                                ),
                                tint = colors.onAccent,
                                modifier = Modifier.size(30.dp)
                            )
                        }
                    }

                    IconButton(
                        onClick = safeNext,
                        modifier = Modifier.testTag("lyrics_next_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.SkipNext,
                            contentDescription = stringResource(R.string.now_playing_next_desc),
                            tint = Color.White,
                            modifier = Modifier.size(30.dp)
                        )
                    }
                }
            }
        }
    }

    if (showSearchSheet) {
        LyricsManualSearchSheet(
            query = lyricsState.manualQuery,
            isSearching = lyricsState.isSearchingManual,
            hasSearched = lyricsState.hasSearchedManually,
            results = lyricsState.searchResults,
            errorMessage = lyricsState.manualSearchError,
            onQueryChange = onManualQueryChange,
            onSearch = { onManualSearch(lyricsState.manualQuery) },
            onSelectCandidate = { candidate ->
                onSelectCandidate(candidate)
                showSearchSheet = false
            },
            onDismiss = { showSearchSheet = false }
        )
    }
}

@Composable
private fun BlurredArtworkBackground(
    albumArtUri: String?,
    accentTint: Color,
    scrimTop: Color,
    scrimBottom: Color
) {
    val context = LocalContext.current
    Box(modifier = Modifier.fillMaxSize()) {
        if (!albumArtUri.isNullOrBlank()) {
            AsyncImage(
                model = ImageRequest.Builder(context)
                    .data(albumArtUri)
                    .crossfade(280)
                    .build(),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        scaleX = 1.18f
                        scaleY = 1.18f
                    }
                    .blur(radius = 54.dp)
            )
        } else {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.radialGradient(
                            colors = listOf(
                                accentTint.copy(alpha = 0.55f),
                                Color(0xFF1A1B22),
                                Color(0xFF0A0B0F)
                            )
                        )
                    )
            )
        }

        // Rich gradient scrim ensures high contrast for glowing white + faded lyrics on all covers
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            scrimTop,
                            Color(0xAA0D0E12),
                            Color(0xC20B0C10),
                            scrimBottom
                        )
                    )
                )
        )
    }
}

@Composable
private fun SyncedLyricsList(
    trackId: String,
    lines: List<LyricLine>,
    activeIndex: Int,
    resumeTick: Int,
    glowColor: Color,
    defaultFontFamily: FontFamily,
    onLineClick: (LyricLine) -> Unit
) {
    val listState = rememberLazyListState()
    val density = LocalDensity.current
    var isUserDragging by remember(trackId, lines) { mutableStateOf(false) }
    var pauseAutoScroll by remember(trackId, lines) { mutableStateOf(false) }
    var dragEndEpoch by remember(trackId, lines) { mutableIntStateOf(0) }
    var hasCenteredOnce by remember(trackId, lines) { mutableStateOf(false) }

    // Detect ONLY real user drag gestures so programmatic animateScrollToItem never cancels itself.
    LaunchedEffect(listState, trackId, lines) {
        listState.interactionSource.interactions.collect { interaction ->
            when (interaction) {
                is DragInteraction.Start -> {
                    isUserDragging = true
                    pauseAutoScroll = true
                }
                is DragInteraction.Stop, is DragInteraction.Cancel -> {
                    isUserDragging = false
                    dragEndEpoch++
                }
            }
        }
    }

    // Resume auto-scroll 3 seconds after manual scrolling & fling momentum stop.
    LaunchedEffect(pauseAutoScroll, isUserDragging, listState.isScrollInProgress, dragEndEpoch) {
        if (pauseAutoScroll && !isUserDragging && !listState.isScrollInProgress) {
            delay(3_000L)
            pauseAutoScroll = false
        }
    }

    // When returning to the app, clear any stale pause so the current line recenters immediately.
    LaunchedEffect(resumeTick) {
        if (resumeTick > 0) {
            pauseAutoScroll = false
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val topPad = (maxHeight / 2f).coerceAtLeast(120.dp)
        val bottomPad = (maxHeight / 2f).coerceAtLeast(120.dp)
        val topPadPx = with(density) { topPad.roundToPx() }
        val fallbackViewportPx = with(density) { maxHeight.roundToPx() }
        val fallbackItemHeightPx = with(density) { 56.dp.roundToPx() }

        LaunchedEffect(trackId, lines, activeIndex, pauseAutoScroll, resumeTick, fallbackViewportPx) {
            if (pauseAutoScroll) return@LaunchedEffect
            val targetIndex = if (activeIndex in lines.indices) activeIndex else 0
            if (targetIndex !in lines.indices) return@LaunchedEffect

            val layoutInfo = listState.layoutInfo
            val viewportHeightPx = layoutInfo.viewportSize.height.takeIf { it > 0 }
                ?: fallbackViewportPx
            val beforePadPx = layoutInfo.beforeContentPadding.takeIf { it > 0 } ?: topPadPx
            val visibleItem = layoutInfo.visibleItemsInfo.firstOrNull { it.index == targetIndex }
            val estimatedItemPx = visibleItem?.size ?: fallbackItemHeightPx
            val centerScrollOffset = (beforePadPx + (estimatedItemPx / 2) - (viewportHeightPx / 2))
                .coerceAtLeast(0)

            if (!hasCenteredOnce) {
                hasCenteredOnce = true
                listState.scrollToItem(index = targetIndex, scrollOffset = centerScrollOffset)
            } else {
                listState.animateScrollToItem(index = targetIndex, scrollOffset = centerScrollOffset)
            }

            // Refine once laid out so tall multi-line or Bangla lyrics land precisely in the centre.
            val updatedLayout = listState.layoutInfo
            val measuredItem = updatedLayout.visibleItemsInfo.firstOrNull { it.index == targetIndex }
            if (measuredItem != null && kotlin.math.abs(measuredItem.size - estimatedItemPx) > 4) {
                val actualViewportPx = updatedLayout.viewportSize.height.takeIf { it > 0 }
                    ?: viewportHeightPx
                val actualBeforePadPx = updatedLayout.beforeContentPadding.takeIf { it > 0 }
                    ?: beforePadPx
                val refinedScrollOffset = (actualBeforePadPx + (measuredItem.size / 2) - (actualViewportPx / 2))
                    .coerceAtLeast(0)
                listState.animateScrollToItem(index = targetIndex, scrollOffset = refinedScrollOffset)
            }
        }

        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .testTag("lyrics_synced_list"),
            contentPadding = PaddingValues(
                start = 26.dp,
                end = 26.dp,
                top = topPad,
                bottom = bottomPad
            ),
            verticalArrangement = Arrangement.spacedBy(22.dp)
        ) {
            itemsIndexed(
                items = lines,
                key = { index, line -> "${line.timestampMs}_$index" },
                contentType = { _, _ -> "lyric_line" }
            ) { index, line ->
                val isActive = index == activeIndex
                val distance = if (activeIndex < 0) 2 else kotlin.math.abs(index - activeIndex)
                val targetAlpha = when {
                    isActive -> 1f
                    distance == 1 -> 0.50f
                    distance == 2 -> 0.34f
                    else -> 0.22f
                }
                val targetScale = if (isActive) 1.0f else 0.93f

                val alpha by animateFloatAsState(
                    targetValue = targetAlpha,
                    animationSpec = tween(260),
                    label = "lyric_alpha"
                )
                val scale by animateFloatAsState(
                    targetValue = targetScale,
                    animationSpec = spring(dampingRatio = 0.8f, stiffness = Spring.StiffnessMediumLow),
                    label = "lyric_scale"
                )

                val lineFont = remember(line.text, defaultFontFamily) {
                    if (LyricsEngine.containsBangla(line.text)) NotoSansBengaliFamily else defaultFontFamily
                }
                val isBanglaLine = lineFont == NotoSansBengaliFamily

                val lineStyle = MaterialTheme.typography.headlineMedium.copy(
                    fontFamily = lineFont,
                    fontWeight = if (isActive) FontWeight.Bold else FontWeight.SemiBold,
                    fontSize = if (isActive) 26.sp else 21.sp,
                    lineHeight = when {
                        isActive && isBanglaLine -> 40.sp
                        isActive -> 34.sp
                        isBanglaLine -> 32.sp
                        else -> 28.sp
                    },
                    shadow = if (isActive) {
                        Shadow(
                            color = glowColor.copy(alpha = 0.85f),
                            offset = Offset.Zero,
                            blurRadius = 28f
                        )
                    } else {
                        null
                    }
                )

                val interactionSource = remember { MutableInteractionSource() }
                Text(
                    text = line.text,
                    style = lineStyle,
                    color = Color.White,
                    modifier = Modifier
                        .fillMaxWidth()
                        .graphicsLayer {
                            this.alpha = alpha
                            scaleX = scale
                            scaleY = scale
                            transformOrigin = TransformOrigin(0f, 0.5f)
                        }
                        .then(
                            if (isActive) {
                                Modifier.drawBehind {
                                    drawRect(
                                        brush = Brush.radialGradient(
                                            colors = listOf(
                                                glowColor.copy(alpha = 0.24f),
                                                Color.Transparent
                                            ),
                                            center = Offset(size.width * 0.25f, size.height * 0.5f),
                                            radius = size.width * 0.85f
                                        )
                                    )
                                }
                            } else {
                                Modifier
                            }
                        )
                        .clickable(
                            interactionSource = interactionSource,
                            indication = null
                        ) {
                            pauseAutoScroll = false
                            onLineClick(line)
                        }
                        .padding(vertical = 4.dp)
                        .testTag(if (isActive) "lyrics_active_line" else "lyrics_line_$index")
                )
            }
        }

        // Top & bottom subtle edge fade masks
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(36.dp)
                .align(Alignment.TopCenter)
                .background(
                    Brush.verticalGradient(
                        listOf(Color(0xB80D0E12), Color.Transparent)
                    )
                )
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(40.dp)
                .align(Alignment.BottomCenter)
                .background(
                    Brush.verticalGradient(
                        listOf(Color.Transparent, Color(0xC2090A0D))
                    )
                )
        )

        // Floating resync pill when user scrolls away manually
        AnimatedVisibility(
            visible = pauseAutoScroll && activeIndex in lines.indices,
            enter = fadeIn(tween(180)),
            exit = fadeOut(tween(140)),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 12.dp)
        ) {
            Row(
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .clip(CircleShape)
                    .background(glowColor)
                    .clickable { pauseAutoScroll = false }
                    .padding(horizontal = 16.dp)
                    .testTag("lyrics_resync_button"),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Filled.MyLocation,
                    contentDescription = null,
                    tint = Color.Black,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = stringResource(R.string.lyrics_resync),
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                    color = Color.Black,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun PlainLyricsView(
    plainLyrics: String,
    defaultFontFamily: FontFamily
) {
    val isBangla = remember(plainLyrics) { LyricsEngine.containsBangla(plainLyrics) }
    val fontFamily = if (isBangla) NotoSansBengaliFamily else defaultFontFamily

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 26.dp, vertical = 20.dp)
            .testTag("lyrics_plain_view"),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(
            text = plainLyrics,
            style = MaterialTheme.typography.titleLarge.copy(
                fontFamily = fontFamily,
                fontWeight = FontWeight.Medium,
                fontSize = 20.sp,
                lineHeight = if (isBangla) 36.sp else 32.sp
            ),
            color = Color.White.copy(alpha = 0.90f)
        )
        Spacer(Modifier.height(32.dp))
    }
}

@Composable
private fun LyricsMessageState(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    body: String,
    accentColor: Color,
    primaryActionLabel: String?,
    onPrimaryAction: (() -> Unit)?,
    secondaryActionLabel: String?,
    onSecondaryAction: (() -> Unit)?,
    primaryTestTag: String = "lyrics_primary_action"
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp, Alignment.CenterVertically)
    ) {
        Box(
            modifier = Modifier
                .size(64.dp)
                .clip(CircleShape)
                .background(Color.White.copy(alpha = 0.12f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = accentColor,
                modifier = Modifier.size(30.dp)
            )
        }
        Text(
            text = title,
            style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
            color = Color.White,
            textAlign = TextAlign.Center
        )
        Text(
            text = body,
            style = MaterialTheme.typography.bodyMedium,
            color = Color.White.copy(alpha = 0.72f),
            textAlign = TextAlign.Center
        )
        if (primaryActionLabel != null && onPrimaryAction != null) {
            Spacer(Modifier.height(4.dp))
            Row(
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .clip(CircleShape)
                    .background(accentColor)
                    .clickable(onClick = onPrimaryAction)
                    .padding(horizontal = 24.dp)
                    .testTag(primaryTestTag),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = primaryActionLabel,
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                    color = ShurDesign.colors.onAccent,
                    maxLines = 1
                )
            }
        }
        if (secondaryActionLabel != null && onSecondaryAction != null) {
            Row(
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.12f))
                    .border(1.dp, Color.White.copy(alpha = 0.22f), CircleShape)
                    .clickable(onClick = onSecondaryAction)
                    .padding(horizontal = 22.dp)
                    .testTag("lyrics_secondary_action"),
                horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Filled.Refresh,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = secondaryActionLabel,
                    style = MaterialTheme.typography.labelLarge,
                    color = Color.White,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun LyricsOverlayCircleButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    testTag: String
) {
    Box(
        modifier = Modifier
            .size(48.dp)
            .clip(CircleShape)
            .background(Color.White.copy(alpha = 0.14f))
            .clickable(onClick = onClick)
            .testTag(testTag),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = Color.White,
            modifier = Modifier.size(22.dp)
        )
    }
}

@Composable
private fun TimingOffsetButton(
    label: String,
    onClick: () -> Unit,
    testTag: String
) {
    Row(
        modifier = Modifier
            .heightIn(min = 48.dp)
            .clip(CircleShape)
            .background(Color.White.copy(alpha = 0.14f))
            .border(1.dp, Color.White.copy(alpha = 0.20f), CircleShape)
            .clickable(onClick = onClick)
            .padding(horizontal = 18.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
            color = Color.White,
            maxLines = 1
        )
    }
}

@Composable
private fun StatusChip(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector? = null,
    testTag: String? = null
) {
    Row(
        modifier = Modifier
            .clip(CircleShape)
            .background(Color.White.copy(alpha = 0.14f))
            .padding(horizontal = 10.dp, vertical = 4.dp)
            .then(if (testTag != null) Modifier.testTag(testTag) else Modifier),
        horizontalArrangement = Arrangement.spacedBy(5.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = Color.White.copy(alpha = 0.85f),
                modifier = Modifier.size(13.dp)
            )
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = Color.White.copy(alpha = 0.85f),
            maxLines = 1
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun LyricsManualSearchSheet(
    query: String,
    isSearching: Boolean,
    hasSearched: Boolean,
    results: List<LyricsCandidate>,
    errorMessage: String?,
    onQueryChange: (String) -> Unit,
    onSearch: () -> Unit,
    onSelectCandidate: (LyricsCandidate) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = ShurDesign.colors
    val spec = ShurDesign.spec
    val type = ShurDesign.type
    val keyboard = LocalSoftwareKeyboardController.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val itemShape = RoundedCornerShape(spec.shapes.smallRadiusDp.dp)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = colors.surfaceContainerLow,
        contentColor = colors.onSurface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.lyrics_picker_title),
                    style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                    color = colors.onSurface
                )
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Filled.Close, contentDescription = "Close", tint = colors.onSurfaceVariant)
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = query,
                    onValueChange = onQueryChange,
                    placeholder = { Text(stringResource(R.string.lyrics_picker_hint)) },
                    singleLine = true,
                    shape = itemShape,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(
                        onSearch = {
                            keyboard?.hide()
                            onSearch()
                        }
                    ),
                    trailingIcon = {
                        if (query.isNotEmpty()) {
                            IconButton(onClick = { onQueryChange("") }) {
                                Icon(
                                    imageVector = Icons.Filled.Close,
                                    contentDescription = "Clear query",
                                    tint = colors.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = colors.accent,
                        unfocusedBorderColor = colors.outlineVariant,
                        focusedTextColor = colors.onSurface,
                        unfocusedTextColor = colors.onSurface,
                        cursorColor = colors.accent
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("lyrics_manual_query_input")
                )

                Box(
                    modifier = Modifier
                        .heightIn(min = 52.dp)
                        .clip(itemShape)
                        .background(colors.accent)
                        .clickable(enabled = !isSearching && query.isNotBlank()) {
                            keyboard?.hide()
                            onSearch()
                        }
                        .padding(horizontal = 16.dp)
                        .testTag("lyrics_manual_search_submit"),
                    contentAlignment = Alignment.Center
                ) {
                    if (isSearching) {
                        CircularProgressIndicator(
                            color = colors.onAccent,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(18.dp)
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Filled.Search,
                            contentDescription = stringResource(R.string.lyrics_search_desc),
                            tint = colors.onAccent,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
            }

            if (isSearching) {
                LinearProgressIndicator(
                    modifier = Modifier.fillMaxWidth(),
                    color = colors.accent,
                    trackColor = colors.surfaceContainerHigh
                )
            }

            if (errorMessage != null) {
                Text(
                    text = errorMessage,
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.onErrorContainer,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(itemShape)
                        .background(colors.errorContainer)
                        .padding(12.dp)
                )
            }

            when {
                !isSearching && results.isEmpty() && hasSearched && errorMessage == null -> {
                    Text(
                        text = stringResource(R.string.lyrics_picker_empty),
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 20.dp)
                    )
                }

                results.isNotEmpty() -> {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 380.dp)
                    ) {
                        itemsIndexed(
                            items = results,
                            key = { idx, item -> "${item.lrclibId ?: idx}_${item.trackName}_${item.artistName}" },
                            contentType = { _, _ -> "lyrics_candidate" }
                        ) { index, candidate ->
                            val isBangla = LyricsEngine.containsBangla(candidate.trackName) ||
                                LyricsEngine.containsBangla(candidate.artistName)
                            val candidateFont = if (isBangla) NotoSansBengaliFamily else type.bodyFamily

                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(itemShape)
                                    .clickable { onSelectCandidate(candidate) }
                                    .padding(horizontal = 8.dp, vertical = 12.dp)
                                    .testTag("lyrics_candidate_$index"),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = candidate.trackName,
                                        style = MaterialTheme.typography.titleMedium.copy(
                                            fontFamily = candidateFont,
                                            fontWeight = FontWeight.Bold
                                        ),
                                        color = colors.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    val badgeText = when {
                                        candidate.hasSynced -> stringResource(R.string.lyrics_badge_synced)
                                        candidate.hasPlain -> stringResource(R.string.lyrics_badge_plain)
                                        candidate.isInstrumental -> stringResource(R.string.lyrics_badge_instrumental)
                                        else -> ""
                                    }
                                    if (badgeText.isNotEmpty()) {
                                        Box(
                                            modifier = Modifier
                                                .padding(start = 8.dp)
                                                .clip(CircleShape)
                                                .background(
                                                    if (candidate.hasSynced) colors.accentContainer
                                                    else colors.surfaceContainer
                                                )
                                                .padding(horizontal = 8.dp, vertical = 2.dp)
                                        ) {
                                            Text(
                                                text = badgeText,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = if (candidate.hasSynced) colors.accentText else colors.onSurfaceVariant,
                                                maxLines = 1
                                            )
                                        }
                                    }
                                }
                                val subtitleParts = buildList {
                                    if (candidate.artistName.isNotBlank()) add(candidate.artistName)
                                    if (candidate.albumName.isNotBlank()) add(candidate.albumName)
                                    if (candidate.durationSeconds > 0) {
                                        add(TimeFormatter.formatDuration(candidate.durationSeconds))
                                    }
                                }
                                Text(
                                    text = subtitleParts.joinToString(" · "),
                                    style = MaterialTheme.typography.bodySmall.copy(fontFamily = candidateFont),
                                    color = colors.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            if (index < results.lastIndex) {
                                HorizontalDivider(color = colors.outlineVariant)
                            }
                        }
                    }
                }
            }
        }
    }
}
