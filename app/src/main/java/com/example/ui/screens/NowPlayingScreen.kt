package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.QueueMusic
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.RepeatOne
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.state.FocusTimerState
import com.example.core.state.PlaybackState
import com.example.core.state.RepeatMode
import com.example.core.state.TimeFormatter
import com.example.core.state.TrackAudioFeatures
import com.example.ui.components.CalmQueueBottomSheet
import com.example.ui.components.HeroAlbumArtwork
import com.example.ui.theme.ShurDesign
import com.example.ui.theme.asShurHeadline

@OptIn(ExperimentalMaterial3Api::class)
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
    onToggleBookmark: (String) -> Unit,
    onPlaySimilar: (String) -> Unit,
    onPlayCalmQueue: () -> Unit,
    onSelectQueueTrack: (String) -> Unit,
    onRemoveQueueTrack: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onCollapse)

    val colors = ShurDesign.colors
    val spec = ShurDesign.spec
    val type = ShurDesign.type
    val track = playbackState.currentTrack
    var showQueueSheet by remember { mutableStateOf(false) }

    if (track == null) {
        Column(
            modifier = modifier
                .fillMaxSize()
                .background(colors.surface)
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 24.dp, vertical = 20.dp),
            verticalArrangement = Arrangement.SpaceBetween,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 540.dp),
                horizontalArrangement = Arrangement.Start
            ) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(colors.surfaceContainer)
                        .clickable(onClick = onCollapse)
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
                modifier = Modifier.widthIn(max = 360.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(72.dp)
                        .clip(CircleShape)
                        .background(colors.surfaceContainer)
                        .border(1.dp, colors.outlineVariant, CircleShape),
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
                    style = MaterialTheme.typography.headlineMedium,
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
                        .clickable(onClick = onCollapse)
                        .padding(horizontal = 24.dp)
                        .testTag("now_playing_go_library_button"),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.now_playing_go_library),
                        style = MaterialTheme.typography.labelLarge,
                        color = colors.onAccent
                    )
                }
            }

            Box(modifier = Modifier.height(24.dp))
        }
        return
    }

    val isBookmarked = playbackState.isInCalmQueue(track.id)

    val playInteraction = remember { MutableInteractionSource() }
    val isPlayPressed by playInteraction.collectIsPressedAsState()
    val playScale by animateFloatAsState(
        targetValue = if (isPlayPressed) 0.94f else 1f,
        animationSpec = spring(dampingRatio = 0.7f, stiffness = 400f),
        label = "play_press_scale"
    )

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(colors.surface)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 20.dp),
        verticalArrangement = Arrangement.SpaceBetween,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Top Contextual Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 540.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(colors.surfaceContainer)
                    .then(
                        if (spec.flags.outlinedControls) {
                            Modifier.border(1.dp, colors.outlineVariant, CircleShape)
                        } else {
                            Modifier
                        }
                    )
                    .clickable(onClick = onCollapse)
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

            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = stringResource(
                        if (spec.flags.monoSubtitles) R.string.now_playing_context_retro
                        else R.string.now_playing_context_minimal
                    ),
                    style = if (spec.flags.monoSubtitles) type.monoMedium else MaterialTheme.typography.labelMedium,
                    color = colors.onSurfaceVariant
                )
                Text(
                    text = stringResource(
                        if (spec.flags.isRetro) R.string.now_playing_mix_retro
                        else R.string.now_playing_mix_minimal
                    ),
                    style = MaterialTheme.typography.labelLarge,
                    color = colors.onSurface
                )
            }

            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(colors.surfaceContainer)
                    .then(
                        if (spec.flags.outlinedControls) {
                            Modifier.border(1.dp, colors.outlineVariant, CircleShape)
                        } else {
                            Modifier
                        }
                    )
                    .clickable { showQueueSheet = true }
                    .testTag("now_playing_queue_button"),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.QueueMusic,
                    contentDescription = stringResource(R.string.now_playing_queue_desc),
                    tint = colors.onSurface,
                    modifier = Modifier.size(22.dp)
                )
            }
        }

        // Hero Artwork + Track Meta + Progress + Controls
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 540.dp)
                .padding(vertical = 20.dp),
            verticalArrangement = Arrangement.spacedBy(24.dp)
        ) {
            HeroAlbumArtwork(
                albumArtUri = track.albumArtUri,
                contentDescription = "${track.title} by ${track.artist} cover art",
                isVinylMode = spec.flags.vinylArtwork,
                isPlaying = playbackState.isPlaying,
                modifier = Modifier.fillMaxWidth()
            )

            // Title & Bookmark
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = track.title.asShurHeadline(spec),
                        style = MaterialTheme.typography.displayLarge,
                        color = colors.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = track.subtitle(isRetro = spec.flags.isRetro, showAlbum = true),
                        style = MaterialTheme.typography.titleLarge,
                        color = colors.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(colors.surfaceContainer)
                        .then(
                            if (spec.flags.outlinedControls) {
                                Modifier.border(1.dp, colors.outlineVariant, CircleShape)
                            } else {
                                Modifier
                            }
                        )
                        .clickable { onToggleBookmark(track.id) }
                        .testTag("now_playing_bookmark_button"),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (isBookmarked) Icons.Filled.Bookmark else Icons.Outlined.BookmarkBorder,
                        contentDescription = stringResource(R.string.now_playing_bookmark_desc),
                        tint = if (isBookmarked) colors.accent else colors.onSurface,
                        modifier = Modifier.size(24.dp)
                    )
                }
            }

            // Progress Bar
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Slider(
                    value = playbackState.progressFraction,
                    onValueChange = onSeekToFraction,
                    colors = SliderDefaults.colors(
                        thumbColor = colors.accent,
                        activeTrackColor = colors.accent,
                        inactiveTrackColor = colors.surfaceContainerHighest
                    ),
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
                            playbackState.positionSeconds,
                            zeroPadMinutes = spec.flags.zeroPaddedTime
                        ),
                        style = type.monoMedium,
                        color = colors.onSurfaceVariant
                    )
                    Text(
                        text = TimeFormatter.formatDuration(
                            playbackState.activeDurationSeconds,
                            zeroPadMinutes = spec.flags.zeroPaddedTime
                        ),
                        style = type.monoMedium,
                        color = colors.onSurfaceVariant
                    )
                }
            }

            // Transport Controls
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onToggleShuffle,
                    modifier = Modifier.testTag("now_playing_shuffle_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Shuffle,
                        contentDescription = stringResource(R.string.now_playing_shuffle_desc),
                        tint = if (playbackState.shuffleEnabled) colors.accent else colors.onSurfaceVariant,
                        modifier = Modifier.size(24.dp)
                    )
                }

                Box(
                    modifier = Modifier
                        .size(56.dp)
                        .clip(CircleShape)
                        .background(colors.surfaceContainer)
                        .then(
                            if (spec.flags.outlinedControls) {
                                Modifier.border(1.dp, colors.outlineVariant, CircleShape)
                            } else {
                                Modifier
                            }
                        )
                        .clickable(onClick = onPrevious)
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
                        .size(72.dp)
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
                    Icon(
                        imageVector = if (playbackState.isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                        contentDescription = stringResource(
                            if (playbackState.isPlaying) R.string.now_playing_pause_desc
                            else R.string.now_playing_play_desc
                        ),
                        tint = colors.onAccent,
                        modifier = Modifier.size(36.dp)
                    )
                }

                Box(
                    modifier = Modifier
                        .size(56.dp)
                        .clip(CircleShape)
                        .background(colors.surfaceContainer)
                        .then(
                            if (spec.flags.outlinedControls) {
                                Modifier.border(1.dp, colors.outlineVariant, CircleShape)
                            } else {
                                Modifier
                            }
                        )
                        .clickable(onClick = onNext)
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

                IconButton(
                    onClick = onCycleRepeat,
                    modifier = Modifier.testTag("now_playing_repeat_button")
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
                        modifier = Modifier.size(24.dp)
                    )
                }
            }
        }

        // Bottom Utility Row
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 540.dp)
        ) {
            HorizontalDivider(thickness = 1.dp, color = colors.outlineVariant)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .clip(CircleShape)
                        .background(colors.accent)
                        .clickable { onPlaySimilar(track.id) }
                        .padding(horizontal = 14.dp)
                        .testTag("now_playing_play_similar_button"),
                    horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Filled.AutoAwesome,
                        contentDescription = null,
                        tint = colors.onAccent,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = stringResource(R.string.now_playing_play_similar),
                        style = MaterialTheme.typography.labelLarge,
                        color = colors.onAccent,
                        maxLines = 1
                    )
                }

                Row(
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .clip(CircleShape)
                        .background(colors.surfaceContainer)
                        .then(
                            if (spec.flags.outlinedControls) {
                                Modifier.border(1.dp, colors.outlineVariant, CircleShape)
                            } else {
                                Modifier
                            }
                        )
                        .clickable(onClick = onOpenFocus)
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
                        style = MaterialTheme.typography.labelLarge,
                        color = colors.onSurface,
                        maxLines = 1
                    )
                }
            }
            Text(
                text = currentTrackFeatures?.summary() ?: stringResource(
                    if (spec.flags.isRetro) R.string.now_playing_badge_retro
                    else R.string.now_playing_badge_minimal
                ),
                style = type.monoMedium,
                color = colors.onSurfaceVariant,
                modifier = Modifier
                    .align(Alignment.CenterHorizontally)
                    .padding(top = 8.dp)
                    .testTag("now_playing_audio_features_badge")
            )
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
}
