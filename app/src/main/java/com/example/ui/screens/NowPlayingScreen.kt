package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.PlaylistAdd
import androidx.compose.material.icons.automirrored.filled.QueueMusic
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Lyrics
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.RepeatOne
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.core.model.Track
import com.example.core.state.FocusTimerState
import com.example.core.state.PlaybackProgressState
import com.example.core.state.PlaybackState
import com.example.core.state.RepeatMode
import com.example.core.state.SleepTimerEngine
import com.example.core.state.TimeFormatter
import com.example.core.state.TrackAudioFeatures
import com.example.core.state.UserPlaylist
import com.example.ui.components.AlbumArtworkImage
import com.example.ui.components.CalmQueueBottomSheet
import com.example.ui.components.HeroAlbumArtwork
import com.example.ui.components.PlaybackSpeedBottomSheet
import com.example.ui.components.PlaylistPickerBottomSheet
import com.example.ui.components.SleepTimerBottomSheet
import com.example.ui.components.rememberThrottledAction
import com.example.ui.theme.ShurDesign
import com.example.ui.theme.asShurHeadline
import com.example.ui.theme.forText
import com.example.ui.theme.shurScreenBackground

@Composable
fun NowPlayingScreen(
    playbackState: PlaybackState,
    focusTimerState: FocusTimerState,
    currentTrackFeatures: TrackAudioFeatures?,
    onCollapse: () -> Unit,
    onOpenFocus: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onSeekToFraction: (Float) -> Unit,
    onToggleShuffle: () -> Unit,
    onCycleRepeat: () -> Unit,
    onSetPlaybackSpeed: (Float) -> Unit,
    onStartSleepTimerMinutes: (Int) -> Unit,
    onStartSleepTimerEndOfSong: () -> Unit,
    onCancelSleepTimer: () -> Unit,
    onToggleBookmark: (String) -> Unit,
    onPlaySimilar: (String) -> Unit,
    onPlayCalmQueue: () -> Unit,
    onSelectQueueTrack: (String) -> Unit,
    onRemoveQueueTrack: (String) -> Unit,
    modifier: Modifier = Modifier,
    playbackProgress: PlaybackProgressState = PlaybackProgressState(
        positionSeconds = playbackState.positionSeconds,
        durationSeconds = playbackState.durationSeconds
    ),
    isFavorite: Boolean = false,
    playlists: List<UserPlaylist> = emptyList(),
    onAddToPlaylist: (String, Track) -> Unit = { _, _ -> },
    onCreatePlaylist: (String, ((String) -> Unit)?) -> Unit = { _, _ -> },
    onOpenLyrics: () -> Unit = {}
) {
    BackHandler(onBack = onCollapse)

    val colors = ShurDesign.colors
    val spec = ShurDesign.spec
    val type = ShurDesign.type
    val track = playbackState.currentTrack
    var showQueueSheet by remember { mutableStateOf(false) }
    var showSpeedSheet by remember { mutableStateOf(false) }
    var showSleepSheet by remember { mutableStateOf(false) }
    var showPlaylistPicker by remember { mutableStateOf(false) }

    val safeCollapse = rememberThrottledAction(cooldownMs = 350L, onAction = onCollapse)
    val safeOpenFocus = rememberThrottledAction(cooldownMs = 350L, onAction = onOpenFocus)
    val safeOpenLyrics = rememberThrottledAction(cooldownMs = 300L, onAction = onOpenLyrics)
    val safePrevious = rememberThrottledAction(cooldownMs = 260L, onAction = onPrevious)
    val safeNext = rememberThrottledAction(cooldownMs = 260L, onAction = onNext)
    val safeToggleBookmark = rememberThrottledAction<String>(cooldownMs = 250L, onAction = onToggleBookmark)
    val safePlaySimilar = rememberThrottledAction<String>(cooldownMs = 400L, onAction = onPlaySimilar)
    val safeCancelSleep = rememberThrottledAction(cooldownMs = 300L, onAction = onCancelSleepTimer)

    val topSafeInsets = WindowInsets.statusBars.union(
        WindowInsets.displayCutout.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)
    )
    val bottomSafeInsets = WindowInsets.navigationBars.union(
        WindowInsets.displayCutout.only(WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal)
    )

    if (track == null) {
        Column(
            modifier = modifier
                .fillMaxSize()
                .shurScreenBackground()
                .windowInsetsPadding(topSafeInsets)
                .windowInsetsPadding(bottomSafeInsets)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 20.dp),
            verticalArrangement = Arrangement.SpaceBetween,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 560.dp),
                horizontalArrangement = Arrangement.Start
            ) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(colors.surfaceContainer)
                        .clickable(onClick = safeCollapse)
                        .testTag("now_playing_collapse_button"),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.KeyboardArrowDown,
                        contentDescription = stringResource(R.string.now_playing_collapse_desc),
                        tint = colors.onSurface,
                        modifier = Modifier.size(24.dp)
                    )
                }
            }

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp),
                modifier = Modifier
                    .widthIn(max = 360.dp)
                    .padding(vertical = 32.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(72.dp)
                        .clip(CircleShape)
                        .background(colors.surfaceContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.MusicNote,
                        contentDescription = null,
                        tint = colors.accent,
                        modifier = Modifier.size(34.dp)
                    )
                }
                Text(
                    text = stringResource(R.string.now_playing_empty_title).asShurHeadline(spec),
                    style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                    color = colors.onSurface,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = stringResource(R.string.now_playing_empty_body),
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
                Row(
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .clip(CircleShape)
                        .background(colors.accent)
                        .clickable(onClick = safeCollapse)
                        .padding(horizontal = 24.dp)
                        .testTag("now_playing_go_library_button"),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.now_playing_go_library),
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                        color = colors.onAccent,
                        maxLines = 1
                    )
                }
            }

            Spacer(modifier = Modifier.height(24.dp))
        }
        return
    }

    val isBookmarked = isFavorite
    val playInteraction = remember { MutableInteractionSource() }
    val isPlayPressed by playInteraction.collectIsPressedAsState()
    val playScale by animateFloatAsState(
        targetValue = if (isPlayPressed) 0.93f else 1f,
        animationSpec = spring(dampingRatio = 0.65f, stiffness = 420f),
        label = "play_press_scale"
    )

    val contextLabel = track.folder.takeIf { it.isNotBlank() && it != "Music" }
        ?: stringResource(R.string.now_playing_mix_minimal)

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .shurScreenBackground()
    ) {
        val isCompactHeight = maxHeight < 700.dp
        val isShortLandscape = maxWidth > maxHeight && maxHeight < 520.dp
        val artHeight = when {
            isShortLandscape -> (maxHeight * 0.48f).coerceAtLeast(180.dp)
            isCompactHeight -> minOf(maxWidth * 0.92f, maxHeight * 0.43f)
            else -> minOf(maxWidth * 0.98f, maxHeight * 0.50f)
        }
        val playButtonSize = if (isCompactHeight) 64.dp else 72.dp
        val skipButtonSize = if (isCompactHeight) 48.dp else 54.dp
        val sectionSpacing = if (isCompactHeight) 14.dp else 22.dp
        val titleFontSize = if (isCompactHeight) 28.sp else 33.sp
        val titleLineHeight = if (isCompactHeight) 32.sp else 37.sp

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            if (spec.flags.isDot) {
                // Dot theme: top bar with crisp circular outlined icons & framed rounded square cover art
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 560.dp)
                        .windowInsetsPadding(topSafeInsets)
                        .padding(horizontal = 20.dp, vertical = 12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(if (isCompactHeight) 14.dp else 22.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(colors.surfaceContainerLow)
                                .border(1.dp, colors.outlineVariant, CircleShape)
                                .clickable(onClick = safeCollapse)
                                .testTag("now_playing_collapse_button"),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Filled.KeyboardArrowDown,
                                contentDescription = stringResource(R.string.now_playing_collapse_desc),
                                tint = colors.onSurface,
                                modifier = Modifier.size(22.dp)
                            )
                        }

                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .padding(horizontal = 12.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = stringResource(R.string.now_playing_context_minimal),
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.onSurfaceVariant,
                                maxLines = 1
                            )
                            Text(
                                text = contextLabel,
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                color = colors.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .background(colors.surfaceContainerLow)
                                    .border(1.dp, colors.outlineVariant, CircleShape)
                                    .clickable(onClick = safeOpenLyrics)
                                    .testTag("now_playing_lyrics_button"),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Lyrics,
                                    contentDescription = stringResource(R.string.now_playing_lyrics_desc),
                                    tint = colors.onSurface,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .background(colors.surfaceContainerLow)
                                    .border(1.dp, colors.outlineVariant, CircleShape)
                                    .clickable { showQueueSheet = true }
                                    .testTag("now_playing_queue_button"),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.QueueMusic,
                                    contentDescription = stringResource(R.string.now_playing_queue_desc),
                                    tint = colors.onSurface,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }

                    val dotArtSize = minOf(this@BoxWithConstraints.maxWidth - 48.dp, artHeight * 0.92f).coerceAtLeast(180.dp)
                    val dotArtShape = RoundedCornerShape(spec.shapes.mediumRadiusDp.dp)
                    AlbumArtworkImage(
                        albumArtUri = track.albumArtUri,
                        contentDescription = "${track.title} by ${track.artist} cover art",
                        isHero = true,
                        modifier = Modifier
                            .size(dotArtSize)
                            .clip(dotArtShape)
                            .border(1.dp, colors.outlineVariant, dotArtShape)
                    )
                }
            } else {
                // Full-bleed edge-to-edge cover art (no box frame, melts into surface below)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(artHeight)
                ) {
                    HeroAlbumArtwork(
                        albumArtUri = track.albumArtUri,
                        contentDescription = "${track.title} by ${track.artist} cover art",
                        isPlaying = playbackState.isPlaying,
                        fadeTargetColor = colors.surface,
                        modifier = Modifier.fillMaxSize()
                    )

                    // Floating top bar over translucent scrim
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .windowInsetsPadding(topSafeInsets)
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OverlayIconButton(
                            icon = Icons.Filled.KeyboardArrowDown,
                            contentDescription = stringResource(R.string.now_playing_collapse_desc),
                            onClick = safeCollapse,
                            testTag = "now_playing_collapse_button"
                        )

                        Text(
                            text = contextLabel.uppercase(),
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 1.2.sp
                            ),
                            color = Color.White.copy(alpha = 0.92f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier
                                .weight(1f, fill = false)
                                .padding(horizontal = 12.dp)
                        )

                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OverlayIconButton(
                                icon = Icons.Filled.Lyrics,
                                contentDescription = stringResource(R.string.now_playing_lyrics_desc),
                                onClick = safeOpenLyrics,
                                testTag = "now_playing_lyrics_button"
                            )
                            OverlayIconButton(
                                icon = Icons.AutoMirrored.Filled.QueueMusic,
                                contentDescription = stringResource(R.string.now_playing_queue_desc),
                                onClick = { showQueueSheet = true },
                                testTag = "now_playing_queue_button"
                            )
                        }
                    }
                }
            }

            // Main controls & track details
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 560.dp)
                    .windowInsetsPadding(bottomSafeInsets)
                    .padding(horizontal = 24.dp)
                    .padding(top = 4.dp, bottom = if (isCompactHeight) 16.dp else 24.dp),
                verticalArrangement = Arrangement.spacedBy(sectionSpacing)
            ) {
                // Title, Artist & Bookmark
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .padding(end = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        val displayTitle = track.title.asShurHeadline(spec)
                        Text(
                            text = displayTitle,
                            style = MaterialTheme.typography.displayLarge.copy(
                                fontWeight = FontWeight.Bold,
                                fontSize = titleFontSize,
                                lineHeight = titleLineHeight,
                                letterSpacing = if (spec.flags.isDot) 0.sp else (-0.6).sp
                            ).forText(displayTitle),
                            color = colors.onSurface,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        val trackSub = track.subtitle(isRetro = false, showAlbum = true)
                        Text(
                            text = trackSub,
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontWeight = FontWeight.SemiBold
                            ).forText(trackSub),
                            color = colors.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(if (spec.flags.isDot) colors.surfaceContainerLow else colors.surfaceContainer)
                                .then(
                                    if (spec.flags.isDot) Modifier.border(1.dp, colors.outlineVariant, CircleShape)
                                    else Modifier
                                )
                                .clickable { showPlaylistPicker = true }
                                .testTag("now_playing_add_to_playlist_button"),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.PlaylistAdd,
                                contentDescription = stringResource(R.string.now_playing_add_to_playlist_desc),
                                tint = colors.onSurface,
                                modifier = Modifier.size(23.dp)
                            )
                        }

                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(
                                    when {
                                        isBookmarked -> colors.accentContainer
                                        spec.flags.isDot -> colors.surfaceContainerLow
                                        else -> colors.surfaceContainer
                                    }
                                )
                                .then(
                                    if (spec.flags.isDot) {
                                        Modifier.border(
                                            1.dp,
                                            if (isBookmarked) colors.accent else colors.outlineVariant,
                                            CircleShape
                                        )
                                    } else {
                                        Modifier
                                    }
                                )
                                .clickable { safeToggleBookmark(track.id) }
                                .testTag("now_playing_bookmark_button"),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (isBookmarked) Icons.Filled.Bookmark else Icons.Outlined.BookmarkBorder,
                                contentDescription = stringResource(R.string.now_playing_bookmark_desc),
                                tint = if (isBookmarked) colors.accent else colors.onSurface,
                                modifier = Modifier.size(23.dp)
                            )
                        }
                    }
                }

                // Slim Seek Bar & Timecodes (isolated from outer screen recomposition)
                NowPlayingSeekSection(
                    progress = playbackProgress,
                    trackDurationSeconds = track.durationSeconds,
                    zeroPadMinutes = spec.flags.zeroPaddedTime,
                    onSeekToFraction = onSeekToFraction,
                    activeColor = colors.accent,
                    inactiveColor = colors.surfaceContainerHighest,
                    textColor = colors.onSurfaceVariant,
                    monoStyle = type.monoMedium.copy(fontWeight = FontWeight.SemiBold)
                )

                // Transport Controls
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .then(
                                if (spec.flags.isDot) {
                                    Modifier
                                        .background(colors.surfaceContainerLow)
                                        .border(
                                            1.dp,
                                            if (playbackState.shuffleEnabled) colors.accent else colors.outlineVariant,
                                            CircleShape
                                        )
                                } else {
                                    Modifier
                                }
                            )
                            .clickable(onClick = onToggleShuffle)
                            .testTag("now_playing_shuffle_button"),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Shuffle,
                            contentDescription = stringResource(R.string.now_playing_shuffle_desc),
                            tint = if (playbackState.shuffleEnabled) colors.accent else colors.onSurfaceVariant,
                            modifier = Modifier.size(22.dp)
                        )
                    }

                    Box(
                        modifier = Modifier
                            .size(skipButtonSize)
                            .clip(CircleShape)
                            .background(if (spec.flags.isDot) colors.surfaceContainerLow else colors.surfaceContainer)
                            .then(
                                if (spec.flags.isDot) Modifier.border(1.dp, colors.outlineVariant, CircleShape)
                                else Modifier
                            )
                            .clickable(onClick = safePrevious)
                            .testTag("now_playing_prev_button"),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.SkipPrevious,
                            contentDescription = stringResource(R.string.now_playing_prev_desc),
                            tint = colors.onSurface,
                            modifier = Modifier.size(28.dp)
                        )
                    }

                    Box(
                        modifier = Modifier
                            .size(playButtonSize)
                            .graphicsLayer {
                                scaleX = playScale
                                scaleY = playScale
                            }
                            .clip(CircleShape)
                            .background(colors.accent)
                            .clickable(
                                interactionSource = playInteraction,
                                indication = null,
                                onClick = onTogglePlayPause
                            )
                            .testTag("now_playing_play_button"),
                        contentAlignment = Alignment.Center
                    ) {
                        val playVisualState = when {
                            playbackState.isBuffering && !playbackState.isPlaying -> 0
                            playbackState.isPlaying -> 1
                            else -> 2
                        }
                        AnimatedContent(
                            targetState = playVisualState,
                            transitionSpec = {
                                fadeIn(animationSpec = tween(140)) togetherWith fadeOut(animationSpec = tween(120))
                            },
                            label = "now_playing_play_icon"
                        ) { state ->
                            when (state) {
                                0 -> CircularProgressIndicator(
                                    color = colors.onAccent,
                                    strokeWidth = 2.5.dp,
                                    modifier = Modifier.size(if (isCompactHeight) 24.dp else 28.dp)
                                )
                                1 -> Icon(
                                    imageVector = Icons.Filled.Pause,
                                    contentDescription = stringResource(R.string.now_playing_pause_desc),
                                    tint = colors.onAccent,
                                    modifier = Modifier.size(if (isCompactHeight) 32.dp else 36.dp)
                                )
                                else -> Icon(
                                    imageVector = Icons.Filled.PlayArrow,
                                    contentDescription = stringResource(R.string.now_playing_play_desc),
                                    tint = colors.onAccent,
                                    modifier = Modifier.size(if (isCompactHeight) 32.dp else 36.dp)
                                )
                            }
                        }
                    }

                    Box(
                        modifier = Modifier
                            .size(skipButtonSize)
                            .clip(CircleShape)
                            .background(if (spec.flags.isDot) colors.surfaceContainerLow else colors.surfaceContainer)
                            .then(
                                if (spec.flags.isDot) Modifier.border(1.dp, colors.outlineVariant, CircleShape)
                                else Modifier
                            )
                            .clickable(onClick = safeNext)
                            .testTag("now_playing_next_button"),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.SkipNext,
                            contentDescription = stringResource(R.string.now_playing_next_desc),
                            tint = colors.onSurface,
                            modifier = Modifier.size(28.dp)
                        )
                    }

                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .then(
                                if (spec.flags.isDot) {
                                    Modifier
                                        .background(colors.surfaceContainerLow)
                                        .border(
                                            1.dp,
                                            if (playbackState.repeatMode != RepeatMode.OFF) colors.accent else colors.outlineVariant,
                                            CircleShape
                                        )
                                } else {
                                    Modifier
                                }
                            )
                            .clickable(onClick = onCycleRepeat)
                            .testTag("now_playing_repeat_button"),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (playbackState.repeatMode == RepeatMode.ONE) {
                                Icons.Filled.RepeatOne
                            } else {
                                Icons.Filled.Repeat
                            },
                            contentDescription = stringResource(R.string.now_playing_repeat_desc),
                            tint = if (playbackState.repeatMode == RepeatMode.OFF) {
                                colors.onSurfaceVariant
                            } else {
                                colors.accent
                            },
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }

                if (spec.flags.isDot) {
                    HorizontalDivider(thickness = 1.dp, color = colors.outlineVariant)
                }

                // Bottom Utility Actions (Play similar + Focus pill + Audio info)
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .clip(CircleShape)
                                .background(colors.accent)
                                .clickable(enabled = !playbackState.isLoadingSimilar) {
                                    safePlaySimilar(track.id)
                                }
                                .padding(horizontal = 16.dp)
                                .testTag("now_playing_play_similar_button"),
                            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (playbackState.isLoadingSimilar) {
                                CircularProgressIndicator(
                                    color = colors.onAccent,
                                    strokeWidth = 2.dp,
                                    modifier = Modifier.size(16.dp)
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Filled.GraphicEq,
                                    contentDescription = null,
                                    tint = colors.onAccent,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            Text(
                                text = stringResource(
                                    if (playbackState.isLoadingSimilar) R.string.now_playing_similar_loading
                                    else R.string.now_playing_play_similar
                                ),
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                color = colors.onAccent,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        Row(
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .clip(CircleShape)
                                .background(if (spec.flags.isDot) colors.surfaceContainerLow else colors.surfaceContainer)
                                .then(
                                    if (spec.flags.outlinedControls) {
                                        Modifier.border(1.dp, colors.outlineVariant, CircleShape)
                                    } else {
                                        Modifier
                                    }
                                )
                                .clickable(onClick = safeOpenFocus)
                                .padding(horizontal = 14.dp)
                                .testTag("now_playing_focus_pill"),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Timer,
                                contentDescription = null,
                                tint = colors.onSurface,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = stringResource(R.string.now_playing_focus_pill, focusTimerState.formattedRemaining),
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                color = colors.onSurface,
                                maxLines = 1
                            )
                        }
                    }

                    // Playback speed + Sleep timer controls
                    val isCustomSpeed = kotlin.math.abs(
                        playbackState.playbackSpeed - SleepTimerEngine.DEFAULT_SPEED
                    ) > 0.015f
                    val sleepTimer = playbackState.sleepTimer
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .clip(CircleShape)
                                .background(
                                    when {
                                        isCustomSpeed -> colors.accentContainer
                                        spec.flags.isDot -> colors.surfaceContainerLow
                                        else -> colors.surfaceContainer
                                    }
                                )
                                .then(
                                    if (spec.flags.outlinedControls) {
                                        Modifier.border(
                                            1.dp,
                                            if (isCustomSpeed) colors.accent else colors.outlineVariant,
                                            CircleShape
                                        )
                                    } else {
                                        Modifier
                                    }
                                )
                                .clickable { showSpeedSheet = true }
                                .padding(horizontal = 14.dp)
                                .testTag("now_playing_speed_button"),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Speed,
                                contentDescription = stringResource(R.string.now_playing_speed_desc),
                                tint = if (isCustomSpeed) colors.accent else colors.onSurface,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = SleepTimerEngine.formatSpeed(playbackState.playbackSpeed),
                                style = type.monoMedium.copy(fontWeight = FontWeight.Bold),
                                color = if (isCustomSpeed) colors.accentText else colors.onSurface,
                                maxLines = 1
                            )
                        }

                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .clip(CircleShape)
                                .background(
                                    when {
                                        sleepTimer.isActive -> colors.accentContainer
                                        spec.flags.isDot -> colors.surfaceContainerLow
                                        else -> colors.surfaceContainer
                                    }
                                )
                                .then(
                                    if (spec.flags.outlinedControls) {
                                        Modifier.border(
                                            1.dp,
                                            if (sleepTimer.isActive) colors.accent else colors.outlineVariant,
                                            CircleShape
                                        )
                                    } else {
                                        Modifier
                                    }
                                )
                                .clickable { showSleepSheet = true }
                                .padding(horizontal = 14.dp)
                                .testTag("now_playing_sleep_button"),
                            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Bedtime,
                                contentDescription = stringResource(R.string.now_playing_sleep_desc),
                                tint = if (sleepTimer.isActive) colors.accent else colors.onSurface,
                                modifier = Modifier.size(18.dp)
                            )
                            val remainingText = sleepTimer.formatRemaining(
                                zeroPadMinutes = spec.flags.zeroPaddedTime
                            )
                            Text(
                                text = when {
                                    !sleepTimer.isActive -> stringResource(R.string.now_playing_sleep_idle)
                                    sleepTimer.isFading -> stringResource(
                                        R.string.now_playing_sleep_fading,
                                        remainingText
                                    )
                                    else -> stringResource(
                                        R.string.now_playing_sleep_active,
                                        remainingText
                                    )
                                },
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                color = if (sleepTimer.isActive) colors.accentText else colors.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        AnimatedVisibility(
                            visible = sleepTimer.isActive,
                            enter = fadeIn(tween(160)) + scaleIn(initialScale = 0.88f, animationSpec = tween(160)),
                            exit = fadeOut(tween(140)) + scaleOut(targetScale = 0.88f, animationSpec = tween(140))
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .background(colors.accentContainer)
                                    .then(
                                        if (spec.flags.outlinedControls) {
                                            Modifier.border(1.dp, colors.accent, CircleShape)
                                        } else {
                                            Modifier
                                        }
                                    )
                                    .clickable(onClick = safeCancelSleep)
                                    .testTag("now_playing_sleep_cancel_button"),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Close,
                                    contentDescription = stringResource(R.string.now_playing_sleep_cancel_desc),
                                    tint = colors.accentText,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showQueueSheet) {
        CalmQueueBottomSheet(
            tracks = playbackState.calmQueueTracks,
            totalDurationSeconds = playbackState.calmQueueTotalSeconds,
            currentTrackId = track.id,
            onPlayAll = onPlayCalmQueue,
            onSelectTrack = onSelectQueueTrack,
            onRemoveTrack = onRemoveQueueTrack,
            onDismiss = { showQueueSheet = false }
        )
    }

    if (showSpeedSheet) {
        PlaybackSpeedBottomSheet(
            currentSpeed = playbackState.playbackSpeed,
            onSelectSpeed = onSetPlaybackSpeed,
            onDismiss = { showSpeedSheet = false }
        )
    }

    if (showSleepSheet) {
        SleepTimerBottomSheet(
            sleepTimer = playbackState.sleepTimer,
            onStartMinutes = onStartSleepTimerMinutes,
            onStartEndOfSong = onStartSleepTimerEndOfSong,
            onCancel = onCancelSleepTimer,
            onDismiss = { showSleepSheet = false }
        )
    }

    if (showPlaylistPicker) {
        PlaylistPickerBottomSheet(
            track = track,
            playlists = playlists,
            onAddToPlaylist = onAddToPlaylist,
            onCreatePlaylist = onCreatePlaylist,
            onDismiss = { showPlaylistPicker = false }
        )
    }
}

@Composable
private fun NowPlayingSeekSection(
    progress: PlaybackProgressState,
    trackDurationSeconds: Int,
    zeroPadMinutes: Boolean,
    onSeekToFraction: (Float) -> Unit,
    activeColor: Color,
    inactiveColor: Color,
    textColor: Color,
    monoStyle: TextStyle
) {
    val activeDurationSeconds = progress.durationSeconds.takeIf { it > 0 } ?: trackDurationSeconds
    Column(verticalArrangement = Arrangement.spacedBy(0.dp)) {
        SlimSeekBar(
            progress = progress.progressFraction(trackDurationSeconds),
            onSeek = onSeekToFraction,
            activeColor = activeColor,
            inactiveColor = inactiveColor,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("now_playing_seekbar")
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = TimeFormatter.formatDuration(
                    progress.positionSeconds,
                    zeroPadMinutes = zeroPadMinutes
                ),
                style = monoStyle,
                color = textColor
            )
            Text(
                text = TimeFormatter.formatDuration(
                    activeDurationSeconds,
                    zeroPadMinutes = zeroPadMinutes
                ),
                style = monoStyle,
                color = textColor
            )
        }
    }
}

@Composable
private fun OverlayIconButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    testTag: String
) {
    Box(
        modifier = Modifier
            .size(48.dp)
            .clip(CircleShape)
            .background(Color.Black.copy(alpha = 0.36f))
            .clickable(onClick = onClick)
            .testTag(testTag),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = Color.White,
            modifier = Modifier.size(23.dp)
        )
    }
}

/**
 * Slim modern seek bar with a 3dp rounded track and tactile handle that expands
 * slightly while scrubbing, while reserving a full 48dp accessible touch height.
 */
@Composable
private fun SlimSeekBar(
    progress: Float,
    onSeek: (Float) -> Unit,
    activeColor: Color,
    inactiveColor: Color,
    modifier: Modifier = Modifier
) {
    val clampedProgress = progress.coerceIn(0f, 1f)
    var isDragging by remember { mutableStateOf(false) }
    var dragProgress by remember { mutableFloatStateOf(clampedProgress) }
    var barWidthPx by remember { mutableFloatStateOf(1f) }
    val latestOnSeek by rememberUpdatedState(onSeek)

    val displayedProgress = if (isDragging) dragProgress else clampedProgress
    val trackHeight by animateDpAsState(
        targetValue = if (isDragging) 5.dp else 3.dp,
        animationSpec = spring(dampingRatio = 0.8f, stiffness = 450f),
        label = "seek_track_height"
    )
    val thumbRadius by animateDpAsState(
        targetValue = if (isDragging) 7.dp else 5.dp,
        animationSpec = spring(dampingRatio = 0.75f, stiffness = 450f),
        label = "seek_thumb_radius"
    )

    Box(
        modifier = modifier
            .heightIn(min = 48.dp)
            .onSizeChanged { size -> barWidthPx = size.width.coerceAtLeast(1).toFloat() }
            .semantics {
                progressBarRangeInfo = ProgressBarRangeInfo(displayedProgress, 0f..1f)
                setProgress { target ->
                    latestOnSeek(target.coerceIn(0f, 1f))
                    true
                }
            }
            .pointerInput(Unit) {
                detectTapGestures { offset ->
                    val fraction = (offset.x / barWidthPx).coerceIn(0f, 1f)
                    latestOnSeek(fraction)
                }
            }
            .pointerInput(Unit) {
                detectHorizontalDragGestures(
                    onDragStart = { offset ->
                        isDragging = true
                        dragProgress = (offset.x / barWidthPx).coerceIn(0f, 1f)
                    },
                    onDragEnd = {
                        latestOnSeek(dragProgress)
                        isDragging = false
                    },
                    onDragCancel = {
                        isDragging = false
                    },
                    onHorizontalDrag = { change, _ ->
                        change.consume()
                        dragProgress = (change.position.x / barWidthPx).coerceIn(0f, 1f)
                    }
                )
            },
        contentAlignment = Alignment.Center
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(20.dp)
        ) {
            val trackHeightPx = trackHeight.toPx()
            val radiusPx = trackHeightPx / 2f
            val thumbRadiusPx = thumbRadius.toPx()
            val centerY = size.height / 2f
            val trackTop = centerY - trackHeightPx / 2f
            val usableWidth = (size.width - thumbRadiusPx * 2f).coerceAtLeast(1f)
            val thumbX = thumbRadiusPx + usableWidth * displayedProgress

            // Inactive background track
            drawRoundRect(
                color = inactiveColor,
                topLeft = Offset(0f, trackTop),
                size = Size(size.width, trackHeightPx),
                cornerRadius = CornerRadius(radiusPx, radiusPx)
            )

            // Active elapsed track
            drawRoundRect(
                color = activeColor,
                topLeft = Offset(0f, trackTop),
                size = Size(thumbX.coerceIn(0f, size.width), trackHeightPx),
                cornerRadius = CornerRadius(radiusPx, radiusPx)
            )

            // Crisp dot thumb
            drawCircle(
                color = activeColor,
                radius = thumbRadiusPx,
                center = Offset(thumbX, centerY)
            )
        }
    }
}
