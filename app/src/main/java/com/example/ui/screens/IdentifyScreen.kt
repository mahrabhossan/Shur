package com.example.ui.screens

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.PlaylistAdd
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SearchOff
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import com.example.core.model.Track
import com.example.core.state.IdentifyState
import com.example.core.state.IdentifyStatus
import com.example.core.state.TimeFormatter
import com.example.ui.components.ThumbnailArtwork
import com.example.ui.components.rememberThrottledAction
import com.example.ui.theme.ShurDesign
import com.example.ui.theme.asShurHeadline
import com.example.ui.theme.forText
import kotlin.math.roundToInt

@Composable
fun IdentifyScreen(
    identifyState: IdentifyState,
    hasMicPermission: () -> Boolean,
    onToggleListening: () -> Unit,
    onMicPermissionDenied: () -> Unit,
    onPlayNow: (Track) -> Unit,
    onAddToCalmQueue: (Track) -> Unit,
    onOpenTestScreen: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val colors = ShurDesign.colors
    val spec = ShurDesign.spec
    val type = ShurDesign.type
    val isListening = identifyState.status == IdentifyStatus.LISTENING
    val isMatching = identifyState.status == IdentifyStatus.MATCHING

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            onToggleListening()
        } else {
            onMicPermissionDenied()
        }
    }

    val ringScale by animateFloatAsState(
        targetValue = if (isListening) 1f + (identifyState.audioLevel * 0.14f) else 1f,
        animationSpec = spring(dampingRatio = 0.6f, stiffness = 320f),
        label = "listen_ring_scale"
    )

    val safeOpenTest = rememberThrottledAction(cooldownMs = 350L, onAction = onOpenTestScreen)
    val safeToggleListening = rememberThrottledAction(cooldownMs = 400L, onAction = onToggleListening)
    val safePlayNow = rememberThrottledAction<Track>(cooldownMs = 350L, onAction = onPlayNow)
    val safeAddToCalmQueue = rememberThrottledAction<Track>(cooldownMs = 300L, onAction = onAddToCalmQueue)

    LazyColumn(
        modifier = modifier
            .fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 24.dp, bottom = 20.dp),
        verticalArrangement = Arrangement.spacedBy(24.dp)
    ) {
        // Header + offline fingerprint index status
        item(key = "identify_header", contentType = "header") {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = stringResource(R.string.identify_title).asShurHeadline(spec),
                        style = MaterialTheme.typography.headlineLarge,
                        color = colors.onSurface,
                        modifier = Modifier.weight(1f)
                    )
                    val btnShape = CircleShape
                    Row(
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .clip(btnShape)
                            .background(colors.surfaceContainerLow)
                            .border(1.dp, colors.outlineVariant, btnShape)
                            .clickable(onClick = safeOpenTest)
                            .padding(horizontal = 12.dp)
                            .testTag("identify_open_test_button"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Assessment,
                            contentDescription = null,
                            tint = colors.accentText,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = stringResource(R.string.identify_open_test),
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.onSurface,
                            maxLines = 1
                        )
                    }
                }
                Text(
                    text = stringResource(
                        if (spec.flags.monoSubtitles) R.string.identify_subtitle_retro
                        else R.string.identify_subtitle_minimal
                    ),
                    style = if (spec.flags.monoSubtitles) type.monoMedium else MaterialTheme.typography.bodyMedium,
                    color = colors.onSurfaceVariant
                )

                if (identifyState.totalTrackCount > 0) {
                    val pillShape = RoundedCornerShape(spec.shapes.smallRadiusDp.dp)
                    Row(
                        modifier = Modifier
                            .padding(top = 4.dp)
                            .clip(pillShape)
                            .background(colors.surfaceContainerLow)
                            .border(1.dp, colors.outlineVariant, pillShape)
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                            .testTag("identify_index_badge"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        if (identifyState.isIndexing) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(12.dp),
                                strokeWidth = 1.8.dp,
                                color = colors.accent
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Filled.GraphicEq,
                                contentDescription = null,
                                tint = colors.accentText,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                        Text(
                            text = if (identifyState.isIndexing) {
                                stringResource(
                                    R.string.identify_index_running,
                                    identifyState.indexedTrackCount.coerceAtMost(identifyState.totalTrackCount),
                                    identifyState.totalTrackCount
                                )
                            } else {
                                stringResource(
                                    R.string.identify_index_ready,
                                    identifyState.indexedTrackCount.coerceAtMost(identifyState.totalTrackCount),
                                    identifyState.totalTrackCount
                                )
                            },
                            style = if (spec.flags.monoSubtitles) type.monoMedium else MaterialTheme.typography.labelSmall,
                            color = colors.onSurfaceVariant
                        )
                    }
                }
            }
        }

        // Listening Button
        item(key = "identify_listen_section", contentType = "listen_button") {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(196.dp)
                        .graphicsLayer {
                            scaleX = ringScale
                            scaleY = ringScale
                        }
                        .clip(CircleShape)
                        .then(
                            if (spec.flags.vinylArtwork) {
                                Modifier
                                    .background(colors.onSurface)
                                    .border(2.dp, colors.outlineVariant, CircleShape)
                                    .padding(10.dp)
                            } else if (spec.flags.isDot) {
                                Modifier
                                    .background(colors.surfaceContainerLow.copy(alpha = 0.92f))
                                    .border(1.dp, colors.outlineVariant, CircleShape)
                                    .padding(14.dp)
                            } else {
                                Modifier
                                    .border(1.dp, colors.outlineVariant, CircleShape)
                                    .padding(14.dp)
                            }
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .clip(CircleShape)
                            .then(
                                if (spec.flags.vinylArtwork) {
                                    Modifier
                                        .border(1.dp, colors.outline, CircleShape)
                                        .padding(12.dp)
                                } else {
                                    Modifier
                                }
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            modifier = Modifier
                                .size(144.dp)
                                .clip(CircleShape)
                                .background(colors.accent)
                                .clickable {
                                    when {
                                        isListening || isMatching -> safeToggleListening()
                                        hasMicPermission() -> safeToggleListening()
                                        else -> permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                    }
                                }
                                .testTag("identify_listen_button"),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterVertically)
                        ) {
                            if (isMatching) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(36.dp),
                                    strokeWidth = 3.dp,
                                    color = colors.onAccent
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Filled.Mic,
                                    contentDescription = stringResource(R.string.identify_tap_listen),
                                    tint = colors.onAccent,
                                    modifier = Modifier.size(40.dp)
                                )
                            }
                            Text(
                                text = when {
                                    isListening -> stringResource(R.string.identify_listening)
                                    isMatching -> stringResource(R.string.identify_matching)
                                    else -> stringResource(R.string.identify_tap_listen)
                                },
                                style = MaterialTheme.typography.labelLarge,
                                color = colors.onAccent
                            )
                        }
                    }
                }

                Text(
                    text = when (identifyState.status) {
                        IdentifyStatus.LISTENING -> stringResource(R.string.identify_status_sampling)
                        IdentifyStatus.MATCHING -> stringResource(R.string.identify_status_matching)
                        IdentifyStatus.PERMISSION_REQUIRED -> stringResource(R.string.identify_status_permission_needed)
                        IdentifyStatus.EMPTY_LIBRARY -> stringResource(R.string.identify_status_empty_library)
                        else -> stringResource(
                            if (spec.flags.isRetro) R.string.identify_status_idle_retro
                            else R.string.identify_status_idle_minimal
                        )
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
            }
        }

        // Result Card
        item(key = "identify_result_section", contentType = "result_card") {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = stringResource(R.string.identify_result_title).asShurHeadline(spec),
                    style = MaterialTheme.typography.headlineMedium,
                    color = colors.onSurface
                )

                val cardShape = RoundedCornerShape(spec.shapes.mediumRadiusDp.dp)
                val resultKey = Triple(
                    identifyState.status,
                    identifyState.matchedTrack?.id,
                    identifyState.alignedHits
                )

                AnimatedContent(
                    targetState = resultKey,
                    transitionSpec = {
                        fadeIn(animationSpec = tween(180)) togetherWith fadeOut(animationSpec = tween(140))
                    },
                    label = "identify_result_transition"
                ) { (status, _, _) ->
                    val track = identifyState.matchedTrack
                    when {
                        status == IdentifyStatus.MATCHED && track != null -> {
                            val confidencePercent = (identifyState.matchConfidence * 100f).roundToInt().coerceIn(0, 100)
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(cardShape)
                                    .background(colors.surfaceContainerLow)
                                    .border(1.dp, colors.outlineVariant, cardShape)
                                    .padding(16.dp)
                                    .testTag("identify_result_matched"),
                                verticalArrangement = Arrangement.spacedBy(16.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                                ) {
                                    ThumbnailArtwork(
                                        albumArtUri = track.albumArtUri,
                                        contentDescription = "${track.title} cover art",
                                        size = 80.dp
                                    )
                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Text(
                                            text = stringResource(
                                                if (spec.flags.monoSubtitles) R.string.identify_matched_retro
                                                else R.string.identify_matched_minimal,
                                                confidencePercent,
                                                identifyState.alignedHits
                                            ),
                                            style = if (spec.flags.monoSubtitles) type.monoMedium else MaterialTheme.typography.labelMedium,
                                            color = colors.accentText,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = track.title,
                                            style = MaterialTheme.typography.titleLarge.forText(track.title),
                                            color = colors.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        val albumMeta = track.albumWithYear()
                                        Text(
                                            text = albumMeta,
                                            style = MaterialTheme.typography.bodyMedium.forText(albumMeta),
                                            color = colors.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        if (identifyState.matchOffsetSeconds > 0) {
                                            Text(
                                                text = stringResource(
                                                    R.string.identify_match_offset,
                                                    TimeFormatter.formatDuration(
                                                        identifyState.matchOffsetSeconds,
                                                        zeroPadMinutes = false
                                                    )
                                                ),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = colors.onSurfaceVariant
                                            )
                                        }
                                    }
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 48.dp)
                                            .clip(CircleShape)
                                            .background(colors.accent)
                                            .clickable { safePlayNow(track) }
                                            .padding(horizontal = 12.dp)
                                            .testTag("identify_play_now_button"),
                                        horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.PlayArrow,
                                            contentDescription = null,
                                            tint = colors.onAccent,
                                            modifier = Modifier.size(20.dp)
                                        )
                                        Text(
                                            text = stringResource(R.string.identify_play_now),
                                            style = MaterialTheme.typography.labelLarge,
                                            color = colors.onAccent,
                                            maxLines = 1
                                        )
                                    }

                                    Row(
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 48.dp)
                                            .clip(CircleShape)
                                            .background(colors.surfaceContainer)
                                            .border(1.dp, colors.outlineVariant, CircleShape)
                                            .clickable { safeAddToCalmQueue(track) }
                                            .padding(horizontal = 12.dp)
                                            .testTag("identify_add_queue_button"),
                                        horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Filled.PlaylistAdd,
                                            contentDescription = null,
                                            tint = colors.onSurface,
                                            modifier = Modifier.size(20.dp)
                                        )
                                        Text(
                                            text = stringResource(R.string.identify_calm_queue),
                                            style = MaterialTheme.typography.labelLarge,
                                            color = colors.onSurface,
                                            maxLines = 1
                                        )
                                    }
                                }
                            }
                        }

                        status == IdentifyStatus.NOT_FOUND -> {
                            ResultMessageCard(
                                icon = Icons.Filled.SearchOff,
                                title = stringResource(R.string.identify_not_found_title),
                                body = stringResource(R.string.identify_not_found_body),
                                tag = "identify_result_not_found"
                            )
                        }

                        status == IdentifyStatus.PERMISSION_REQUIRED -> {
                            ResultMessageCard(
                                icon = Icons.Filled.MicOff,
                                title = stringResource(R.string.identify_permission_title),
                                body = stringResource(R.string.identify_permission_body),
                                tag = "identify_result_permission"
                            )
                        }

                        status == IdentifyStatus.EMPTY_LIBRARY -> {
                            ResultMessageCard(
                                icon = Icons.Filled.MusicNote,
                                title = stringResource(R.string.identify_empty_title),
                                body = stringResource(R.string.identify_empty_body),
                                tag = "identify_result_empty"
                            )
                        }

                        else -> {
                            ResultMessageCard(
                                icon = Icons.Filled.GraphicEq,
                                title = stringResource(R.string.identify_idle_result_title),
                                body = stringResource(R.string.identify_idle_result_body),
                                tag = "identify_result_idle"
                            )
                        }
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
        }
    }
}

@Composable
private fun ResultMessageCard(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    body: String,
    tag: String
) {
    val colors = ShurDesign.colors
    val spec = ShurDesign.spec
    val cardShape = RoundedCornerShape(spec.shapes.mediumRadiusDp.dp)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(cardShape)
            .background(colors.surfaceContainerLow)
            .border(1.dp, colors.outlineVariant, cardShape)
            .padding(24.dp)
            .testTag(tag),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = colors.onSurfaceVariant,
            modifier = Modifier.size(32.dp)
        )
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = colors.onSurface,
            textAlign = TextAlign.Center
        )
        Text(
            text = body,
            style = MaterialTheme.typography.bodyMedium,
            color = colors.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
    }
}
