package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.QueueMusic
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.Spa
import androidx.compose.material.icons.filled.VolumeDown
import androidx.compose.material.icons.filled.VolumeOff
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.core.model.Track
import com.example.core.state.BreakAudioMode
import com.example.core.state.FocusPlaylistOption
import com.example.core.state.FocusTimerState
import com.example.core.state.TimeFormatter
import com.example.core.state.TimerPhase
import com.example.core.state.TimerPreset
import com.example.ui.components.ThumbnailArtwork
import com.example.ui.theme.ShurDesign
import com.example.ui.theme.asShurHeadline
import com.example.ui.theme.forText
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FocusScreen(
    timerState: FocusTimerState,
    calmQueue: List<Track>,
    calmQueueTotalSeconds: Int,
    playlistOptions: List<FocusPlaylistOption>,
    recentDays: List<Triple<String, String, Int>>,
    onSelectPreset: (TimerPreset) -> Unit,
    onUpdateCustomFocusMinutes: (Int) -> Unit,
    onUpdateCustomBreakMinutes: (Int) -> Unit,
    onSelectBreakAudioMode: (BreakAudioMode) -> Unit,
    onSelectFocusPlaylist: (String) -> Unit,
    onSwitchPhase: (TimerPhase) -> Unit,
    onToggleRunning: () -> Unit,
    onReset: () -> Unit,
    onPlayCalmQueue: () -> Unit,
    onAutoFillCalmQueue: () -> Unit,
    onTrackClick: (Track) -> Unit,
    onOpenStats: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = ShurDesign.colors
    val spec = ShurDesign.spec
    val type = ShurDesign.type
    val cardShape = RoundedCornerShape(spec.shapes.mediumRadiusDp.dp)
    var showPlaylistSheet by remember { mutableStateOf(false) }

    val selectedPlaylist = remember(playlistOptions, timerState.playlistKey) {
        playlistOptions.firstOrNull { it.key == timerState.playlistKey }
            ?: playlistOptions.firstOrNull()
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 24.dp, bottom = 24.dp)
    ) {
        // Header with Daily Focus pill
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = stringResource(R.string.focus_title).asShurHeadline(spec),
                        style = MaterialTheme.typography.headlineLarge,
                        color = colors.onSurface
                    )
                    Text(
                        text = stringResource(
                            if (spec.flags.monoSubtitles) R.string.focus_subtitle_retro
                            else R.string.focus_subtitle_minimal
                        ),
                        style = if (spec.flags.monoSubtitles) type.monoMedium else MaterialTheme.typography.bodyMedium,
                        color = colors.onSurfaceVariant
                    )
                }

                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(colors.surfaceContainer)
                        .border(1.dp, colors.outlineVariant, CircleShape)
                        .padding(horizontal = 12.dp, vertical = 8.dp)
                        .testTag("focus_today_badge")
                ) {
                    Text(
                        text = stringResource(R.string.focus_daily_today_badge, timerState.todayFocusMinutes),
                        style = type.monoMedium,
                        color = colors.accentText,
                        maxLines = 1
                    )
                }
            }
            Spacer(Modifier.height(20.dp))
        }

        // Timer Card
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(cardShape)
                    .background(colors.surfaceContainerLow)
                    .border(1.dp, colors.outlineVariant, cardShape)
                    .padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Preset Tabs: 25/5, 50/10, Custom
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val presets = listOf(
                        TimerPreset.FOCUS_25_5 to R.string.focus_preset_25_5,
                        TimerPreset.DEEP_50_10 to R.string.focus_preset_50_10,
                        TimerPreset.CUSTOM to R.string.focus_preset_custom
                    )
                    presets.forEach { (preset, labelRes) ->
                        val selected = timerState.selectedPreset == preset
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .clip(CircleShape)
                                .background(
                                    when {
                                        selected -> colors.accent
                                        spec.flags.isDot -> colors.surfaceContainerLow
                                        else -> colors.surfaceContainer
                                    }
                                )
                                .then(
                                    if (!selected && spec.flags.outlinedControls) {
                                        Modifier.border(1.dp, colors.outlineVariant, CircleShape)
                                    } else {
                                        Modifier
                                    }
                                )
                                .clickable { onSelectPreset(preset) }
                                .testTag("focus_preset_${preset.name.lowercase()}"),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = stringResource(labelRes),
                                style = MaterialTheme.typography.labelLarge,
                                color = if (selected) colors.onAccent else colors.onSurfaceVariant,
                                maxLines = 1
                            )
                        }
                    }
                }

                // Inline Custom Study / Break Steppers
                AnimatedVisibility(visible = timerState.selectedPreset == TimerPreset.CUSTOM) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(spec.shapes.smallRadiusDp.dp))
                            .background(colors.surfaceContainer)
                            .border(1.dp, colors.outlineVariant, RoundedCornerShape(spec.shapes.smallRadiusDp.dp))
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        DurationStepper(
                            label = stringResource(R.string.focus_custom_study_label),
                            minutes = timerState.customFocusMinutes,
                            decDesc = stringResource(R.string.focus_custom_dec_study_desc),
                            incDesc = stringResource(R.string.focus_custom_inc_study_desc),
                            testTagPrefix = "focus_custom_study",
                            onDecrement = { onUpdateCustomFocusMinutes(timerState.customFocusMinutes - 5) },
                            onIncrement = { onUpdateCustomFocusMinutes(timerState.customFocusMinutes + 5) },
                            modifier = Modifier.weight(1f)
                        )
                        DurationStepper(
                            label = stringResource(R.string.focus_custom_break_label),
                            minutes = timerState.customBreakMinutes,
                            decDesc = stringResource(R.string.focus_custom_dec_break_desc),
                            incDesc = stringResource(R.string.focus_custom_inc_break_desc),
                            testTagPrefix = "focus_custom_break",
                            onDecrement = { onUpdateCustomBreakMinutes(timerState.customBreakMinutes - 1) },
                            onIncrement = { onUpdateCustomBreakMinutes(timerState.customBreakMinutes + 1) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                // Countdown Display (Cassette Window in Retro theme!)
                if (spec.flags.cassetteTimer) {
                    CassetteWindowReadout(
                        formattedTime = timerState.formattedRemaining,
                        phaseLabel = if (timerState.phase == TimerPhase.BREAK) {
                            stringResource(R.string.focus_phase_break)
                        } else {
                            stringResource(R.string.focus_cassette_label)
                        },
                        isRunning = timerState.isRunning
                    )
                } else {
                    Column(
                        modifier = Modifier.padding(vertical = 4.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = if (timerState.phase == TimerPhase.BREAK) {
                                stringResource(R.string.focus_phase_break)
                            } else {
                                stringResource(
                                    R.string.focus_phase_focus,
                                    timerState.sessionNumber,
                                    timerState.totalSessions
                                )
                            },
                            style = MaterialTheme.typography.labelLarge,
                            color = if (timerState.phase == TimerPhase.BREAK) colors.accentText else colors.onSurfaceVariant,
                            modifier = Modifier.testTag("focus_phase_label")
                        )
                        Text(
                            text = timerState.formattedRemaining,
                            style = when {
                                spec.flags.isDot -> MaterialTheme.typography.displayLarge.copy(
                                    fontFamily = type.displayFamily,
                                    fontSize = 44.sp,
                                    lineHeight = 48.sp,
                                    letterSpacing = 1.sp,
                                    fontFeatureSettings = "tnum"
                                )
                                spec.flags.isPoster -> MaterialTheme.typography.displayLarge.copy(
                                    fontFeatureSettings = "tnum"
                                )
                                else -> type.monoLarge
                            },
                            color = colors.onSurface,
                            modifier = Modifier.testTag("focus_timer_readout")
                        )
                    }
                }

                // Thin Progress Strip
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(4.dp)
                        .clip(CircleShape)
                        .background(colors.surfaceContainerHighest)
                ) {
                    if (timerState.progressFraction > 0f) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(timerState.progressFraction.coerceIn(0.02f, 1f))
                                .height(4.dp)
                                .clip(CircleShape)
                                .background(colors.accent)
                        )
                    }
                }

                // Primary Actions: Start/Pause + Reset + Switch phase
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .clip(CircleShape)
                            .background(colors.accent)
                            .clickable(onClick = onToggleRunning)
                            .padding(horizontal = 16.dp)
                            .testTag("focus_start_pause_button"),
                        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = if (timerState.isRunning) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                            contentDescription = null,
                            tint = colors.onAccent,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = stringResource(if (timerState.isRunning) R.string.focus_pause else R.string.focus_start),
                            style = MaterialTheme.typography.labelLarge,
                            color = colors.onAccent
                        )
                    }

                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .clip(CircleShape)
                            .background(if (spec.flags.isDot) colors.surfaceContainerLow else colors.surfaceContainer)
                            .border(1.dp, colors.outlineVariant, CircleShape)
                            .clickable(onClick = onReset)
                            .padding(horizontal = 16.dp)
                            .testTag("focus_reset_button"),
                        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Refresh,
                            contentDescription = null,
                            tint = colors.onSurface,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = stringResource(
                                if (spec.flags.isRetro) R.string.focus_reset_retro
                                else R.string.focus_reset_minimal
                            ),
                            style = MaterialTheme.typography.labelLarge,
                            color = colors.onSurface
                        )
                    }
                }

                // Quick phase switch ("Break now" / "Back to focus")
                val targetPhase = if (timerState.phase == TimerPhase.FOCUS) TimerPhase.BREAK else TimerPhase.FOCUS
                Row(
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .clip(CircleShape)
                        .clickable { onSwitchPhase(targetPhase) }
                        .padding(horizontal = 16.dp)
                        .testTag("focus_switch_phase_button"),
                    horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Filled.SkipNext,
                        contentDescription = null,
                        tint = colors.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = stringResource(
                            if (timerState.phase == TimerPhase.FOCUS) R.string.focus_skip_to_break
                            else R.string.focus_skip_to_focus
                        ),
                        style = MaterialTheme.typography.labelLarge,
                        color = colors.onSurfaceVariant
                    )
                }
            }
            Spacer(Modifier.height(16.dp))
        }

        // Study Audio & Break Behavior Card
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(cardShape)
                    .background(colors.surfaceContainerLow)
                    .border(1.dp, colors.outlineVariant, cardShape)
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Text(
                    text = stringResource(R.string.focus_audio_section).asShurHeadline(spec),
                    style = MaterialTheme.typography.titleLarge,
                    color = colors.onSurface
                )

                // Chosen Focus Playlist Row
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 56.dp)
                        .clip(RoundedCornerShape(spec.shapes.smallRadiusDp.dp))
                        .background(colors.surfaceContainer)
                        .border(1.dp, colors.outlineVariant, RoundedCornerShape(spec.shapes.smallRadiusDp.dp))
                        .clickable { showPlaylistSheet = true }
                        .padding(horizontal = 14.dp, vertical = 10.dp)
                        .testTag("focus_playlist_selector"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.QueueMusic,
                            contentDescription = null,
                            tint = colors.accent,
                            modifier = Modifier.size(22.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = selectedPlaylist?.label ?: stringResource(R.string.focus_queue_title_minimal),
                                style = MaterialTheme.typography.titleMedium,
                                color = colors.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            val count = selectedPlaylist?.trackCount ?: 0
                            Text(
                                text = if (count == 0) {
                                    stringResource(R.string.focus_playlist_empty_note)
                                } else if (count == 1) {
                                    stringResource(R.string.focus_playlist_one_track)
                                } else {
                                    stringResource(R.string.focus_playlist_track_count, count)
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    Text(
                        text = stringResource(R.string.focus_playlist_change),
                        style = MaterialTheme.typography.labelLarge,
                        color = colors.accentText
                    )
                }

                // At Break Behavior Toggle: Pause / Fade
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = stringResource(R.string.focus_break_audio_label),
                            style = MaterialTheme.typography.labelLarge,
                            color = colors.onSurface
                        )
                        Text(
                            text = stringResource(
                                if (timerState.breakAudioMode == BreakAudioMode.PAUSE) {
                                    R.string.focus_break_mode_pause_hint
                                } else {
                                    R.string.focus_break_mode_fade_hint
                                }
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        BreakModeChip(
                            selected = timerState.breakAudioMode == BreakAudioMode.PAUSE,
                            label = stringResource(R.string.focus_break_mode_pause),
                            icon = Icons.Filled.VolumeOff,
                            testTag = "focus_break_mode_pause",
                            onClick = { onSelectBreakAudioMode(BreakAudioMode.PAUSE) },
                            modifier = Modifier.weight(1f)
                        )
                        BreakModeChip(
                            selected = timerState.breakAudioMode == BreakAudioMode.FADE,
                            label = stringResource(R.string.focus_break_mode_fade),
                            icon = Icons.Filled.VolumeDown,
                            testTag = "focus_break_mode_fade",
                            onClick = { onSelectBreakAudioMode(BreakAudioMode.FADE) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
        }

        // Daily Focus Minutes History Card
        item {
            DailyFocusCard(
                todayMinutes = timerState.todayFocusMinutes,
                recentDays = recentDays,
                onOpenStats = onOpenStats
            )
            Spacer(Modifier.height(24.dp))
        }

        // Calm Queue Header
        item {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Bottom
                ) {
                    Text(
                        text = stringResource(
                            if (spec.flags.isRetro) R.string.focus_queue_title_retro
                            else R.string.focus_queue_title_minimal
                        ).asShurHeadline(spec),
                        style = MaterialTheme.typography.headlineMedium,
                        color = colors.onSurface,
                        modifier = Modifier
                            .weight(1f)
                            .padding(end = 12.dp)
                    )
                    Text(
                        text = TimeFormatter.formatDuration(calmQueueTotalSeconds),
                        style = type.monoMedium,
                        color = colors.onSurfaceVariant,
                        maxLines = 1
                    )
                }

                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .clip(CircleShape)
                            .background(colors.surfaceContainer)
                            .border(1.dp, colors.outlineVariant, CircleShape)
                            .clickable(onClick = onAutoFillCalmQueue)
                            .padding(horizontal = 14.dp)
                            .testTag("focus_auto_calm_button"),
                        horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Spa,
                            contentDescription = null,
                            tint = colors.accent,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = stringResource(R.string.focus_auto_calm_button),
                            style = MaterialTheme.typography.labelLarge,
                            color = colors.onSurface,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    if (calmQueue.isNotEmpty()) {
                        Row(
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .clip(CircleShape)
                                .background(colors.accent)
                                .clickable(onClick = onPlayCalmQueue)
                                .padding(horizontal = 16.dp)
                                .testTag("focus_play_queue_button"),
                            horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Filled.PlayArrow,
                                contentDescription = null,
                                tint = colors.onAccent,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = stringResource(R.string.focus_play_queue),
                                style = MaterialTheme.typography.labelLarge,
                                color = colors.onAccent,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
        }

        if (calmQueue.isEmpty()) {
            item {
                Text(
                    text = stringResource(R.string.focus_queue_empty),
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 20.dp)
                )
            }
        } else if (spec.flags.isDot) {
            item(key = "calm_queue_dot_card", contentType = "calm_queue_card") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(cardShape)
                        .background(colors.surfaceContainerLow)
                        .border(1.dp, colors.outlineVariant, cardShape)
                        .padding(horizontal = 16.dp, vertical = 4.dp)
                ) {
                    calmQueue.forEachIndexed { index, track ->
                        val isFirst = index == 0
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 64.dp)
                                .clickable { onTrackClick(track) }
                                .padding(vertical = 12.dp)
                                .testTag("calm_queue_row_${track.id}"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                modifier = Modifier.weight(1f),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                ThumbnailArtwork(
                                    albumArtUri = track.albumArtUri,
                                    contentDescription = track.title,
                                    size = 48.dp
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = track.title,
                                        style = MaterialTheme.typography.titleMedium.forText(track.title),
                                        color = if (isFirst) colors.accentText else colors.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    val sub = if (isFirst) {
                                        "${track.artist} · ${stringResource(R.string.focus_playing_next)}"
                                    } else {
                                        track.artist
                                    }
                                    Text(
                                        text = sub,
                                        style = MaterialTheme.typography.bodyMedium.forText(sub),
                                        color = colors.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            Text(
                                text = TimeFormatter.formatDuration(track.durationSeconds),
                                style = type.monoMedium,
                                color = colors.onSurfaceVariant
                            )
                        }
                        if (index < calmQueue.lastIndex) {
                            HorizontalDivider(thickness = 1.dp, color = colors.outlineVariant)
                        }
                    }
                }
            }
        } else {
            itemsIndexed(
                items = calmQueue,
                key = { _, track -> track.id },
                contentType = { _, _ -> "calm_track" }
            ) { index, track ->
                val isFirst = index == 0
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 64.dp)
                        .clickable { onTrackClick(track) }
                        .padding(vertical = 12.dp)
                        .testTag("calm_queue_row_${track.id}"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        ThumbnailArtwork(
                            albumArtUri = track.albumArtUri,
                            contentDescription = track.title,
                            size = 48.dp
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = track.title,
                                style = MaterialTheme.typography.titleMedium.forText(track.title),
                                color = if (isFirst) colors.accentText else colors.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = when {
                                    isFirst && spec.flags.isRetro -> "${track.artist} · Side A"
                                    isFirst -> "${track.artist} · ${stringResource(R.string.focus_playing_next)}"
                                    else -> track.artist
                                },
                                style = MaterialTheme.typography.bodyMedium.forText(track.artist),
                                color = colors.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    Text(
                        text = TimeFormatter.formatDuration(track.durationSeconds),
                        style = type.monoMedium,
                        color = colors.onSurfaceVariant
                    )
                }
                HorizontalDivider(thickness = 1.dp, color = colors.outlineVariant)
            }
        }
    }

    if (showPlaylistSheet) {
        FocusPlaylistPickerSheet(
            options = playlistOptions,
            selectedKey = timerState.playlistKey,
            onSelect = { key ->
                onSelectFocusPlaylist(key)
                showPlaylistSheet = false
            },
            onDismiss = { showPlaylistSheet = false }
        )
    }
}

@Composable
private fun DurationStepper(
    label: String,
    minutes: Int,
    decDesc: String,
    incDesc: String,
    testTagPrefix: String,
    onDecrement: () -> Unit,
    onIncrement: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = ShurDesign.colors
    val type = ShurDesign.type

    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = colors.onSurfaceVariant
        )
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
                    .clickable(onClick = onDecrement)
                    .testTag("${testTagPrefix}_dec"),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Filled.Remove,
                    contentDescription = decDesc,
                    tint = colors.onSurface,
                    modifier = Modifier.size(18.dp)
                )
            }

            Text(
                text = "${minutes}m",
                style = type.monoMedium,
                color = colors.onSurface,
                modifier = Modifier.widthIn(min = 36.dp)
            )

            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(colors.surfaceContainerLow)
                    .border(1.dp, colors.outlineVariant, CircleShape)
                    .clickable(onClick = onIncrement)
                    .testTag("${testTagPrefix}_inc"),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Filled.Add,
                    contentDescription = incDesc,
                    tint = colors.onSurface,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@Composable
private fun BreakModeChip(
    selected: Boolean,
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    testTag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = ShurDesign.colors
    Row(
        modifier = modifier
            .heightIn(min = 48.dp)
            .clip(CircleShape)
            .background(if (selected) colors.accent else colors.surfaceContainer)
            .border(1.dp, if (selected) colors.accent else colors.outlineVariant, CircleShape)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp)
            .testTag(testTag),
        horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (selected) colors.onAccent else colors.onSurfaceVariant,
            modifier = Modifier.size(18.dp)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = if (selected) colors.onAccent else colors.onSurfaceVariant,
            maxLines = 1
        )
    }
}

@Composable
private fun DailyFocusCard(
    todayMinutes: Int,
    recentDays: List<Triple<String, String, Int>>,
    onOpenStats: () -> Unit
) {
    val colors = ShurDesign.colors
    val spec = ShurDesign.spec
    val type = ShurDesign.type
    val cardShape = RoundedCornerShape(spec.shapes.mediumRadiusDp.dp)
    val maxMinutes = remember(recentDays, todayMinutes) {
        maxOf(recentDays.maxOfOrNull { it.third } ?: 0, todayMinutes, 25)
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(cardShape)
            .background(colors.surfaceContainerLow)
            .border(1.dp, colors.outlineVariant, cardShape)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Bottom
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = stringResource(R.string.focus_daily_title).asShurHeadline(spec),
                    style = MaterialTheme.typography.titleLarge,
                    color = colors.onSurface
                )
                Text(
                    text = stringResource(R.string.focus_daily_today_sub),
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant
                )
            }
            Text(
                text = stringResource(R.string.focus_daily_today_large, todayMinutes),
                style = type.monoMedium,
                color = colors.accentText,
                modifier = Modifier.testTag("focus_daily_minutes_value")
            )
        }

        // 7-day minimal bar strip
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(68.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Bottom
        ) {
            recentDays.forEachIndexed { idx, (_, label, minutes) ->
                val isToday = idx == recentDays.lastIndex
                val displayMinutes = if (isToday) maxOf(minutes, todayMinutes) else minutes
                val ratio = (displayMinutes.toFloat() / maxMinutes.toFloat()).coerceIn(0.08f, 1f)
                Column(
                    modifier = Modifier.weight(1f),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp, Alignment.Bottom)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(0.55f)
                            .height((40.dp * ratio))
                            .clip(RoundedCornerShape(4.dp))
                            .background(
                                when {
                                    isToday && displayMinutes > 0 -> colors.accent
                                    displayMinutes > 0 -> colors.accent.copy(alpha = 0.45f)
                                    else -> colors.surfaceContainerHighest
                                }
                            )
                    )
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isToday) colors.onSurface else colors.onSurfaceVariant,
                        maxLines = 1
                    )
                }
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .clip(CircleShape)
                .background(colors.surfaceContainer)
                .border(1.dp, colors.outlineVariant, CircleShape)
                .clickable(onClick = onOpenStats)
                .padding(horizontal = 16.dp)
                .testTag("focus_my_stats_button"),
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Filled.BarChart,
                contentDescription = null,
                tint = colors.accent,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = stringResource(R.string.stats_focus_open_button),
                style = MaterialTheme.typography.labelLarge,
                color = colors.onSurface,
                maxLines = 1
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FocusPlaylistPickerSheet(
    options: List<FocusPlaylistOption>,
    selectedKey: String,
    onSelect: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = ShurDesign.colors
    val spec = ShurDesign.spec
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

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
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = stringResource(R.string.focus_playlist_picker_title).asShurHeadline(spec),
                style = MaterialTheme.typography.headlineMedium,
                color = colors.onSurface
            )

            LazyColumn(modifier = Modifier.fillMaxWidth()) {
                items(
                    items = options,
                    key = { it.key },
                    contentType = { "playlist_option" }
                ) { option ->
                    val isSelected = option.key == selectedKey
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 56.dp)
                            .clickable { onSelect(option.key) }
                            .padding(vertical = 10.dp)
                            .testTag("focus_playlist_option_${option.key}"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = option.label,
                                style = MaterialTheme.typography.titleMedium,
                                color = if (isSelected) colors.accentText else colors.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${option.subtitle} · ${option.trackCount} ${if (option.trackCount == 1) "track" else "tracks"}",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (isSelected) {
                            Icon(
                                imageVector = Icons.Filled.Check,
                                contentDescription = stringResource(R.string.themes_active),
                                tint = colors.accent,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                    HorizontalDivider(thickness = 1.dp, color = colors.outlineVariant)
                }
            }
        }
    }
}

@Composable
private fun CassetteWindowReadout(
    formattedTime: String,
    phaseLabel: String,
    isRunning: Boolean
) {
    val colors = ShurDesign.colors
    val type = ShurDesign.type
    val rotationProvider: () -> Float = if (isRunning) {
        val infiniteTransition = rememberInfiniteTransition(label = "tape_reel")
        val reelAngleState = infiniteTransition.animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 4500, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "tape_angle"
        )
        val provider: () -> Float = { reelAngleState.value }
        provider
    } else {
        { 0f }
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(colors.surfaceContainerLowest)
            .border(1.dp, colors.outlineVariant, RoundedCornerShape(12.dp))
            .padding(horizontal = 16.dp, vertical = 14.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        TapeReelIcon(rotationProvider = rotationProvider)
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = formattedTime,
                style = type.monoLarge,
                color = colors.onSurface,
                modifier = Modifier.testTag("focus_timer_readout")
            )
            Text(
                text = phaseLabel,
                style = type.monoMedium,
                color = colors.onSurfaceVariant
            )
        }
        TapeReelIcon(rotationProvider = rotationProvider)
    }
}

@Composable
private fun TapeReelIcon(rotationProvider: () -> Float) {
    val color = ShurDesign.colors.onSurfaceVariant
    Canvas(
        modifier = Modifier
            .size(30.dp)
            .graphicsLayer { rotationZ = rotationProvider() }
    ) {
        val center = Offset(size.width / 2f, size.height / 2f)
        val outerR = size.minDimension / 2f - 2f
        drawCircle(color = color, radius = outerR, center = center, style = Stroke(width = 3.5f))
        drawCircle(color = color, radius = 4f, center = center)
        for (i in 0 until 3) {
            val angle = (i * 120.0) * PI / 180.0
            val sx = center.x + cos(angle).toFloat() * (outerR * 0.45f)
            val sy = center.y + sin(angle).toFloat() * (outerR * 0.45f)
            val ex = center.x + cos(angle).toFloat() * (outerR * 0.85f)
            val ey = center.y + sin(angle).toFloat() * (outerR * 0.85f)
            drawLine(color = color, start = Offset(sx, sy), end = Offset(ex, ey), strokeWidth = 2.5f)
        }
    }
}
