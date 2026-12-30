package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.model.Track
import com.example.core.state.TimeFormatter
import com.example.ui.theme.ShurDesign
import com.example.ui.theme.asShurHeadline

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CalmQueueBottomSheet(
    tracks: List<Track>,
    totalDurationSeconds: Int,
    currentTrackId: String?,
    onPlayAll: () -> Unit,
    onSelectTrack: (String) -> Unit,
    onRemoveTrack: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = ShurDesign.colors
    val spec = ShurDesign.spec
    val type = ShurDesign.type
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val safePlayAll = rememberThrottledAction(cooldownMs = 350L) {
        onPlayAll()
        onDismiss()
    }
    val safeSelectTrack = rememberThrottledAction<String>(cooldownMs = 300L) { id ->
        onSelectTrack(id)
        onDismiss()
    }
    val safeRemoveTrack = rememberThrottledAction<String>(cooldownMs = 250L, onAction = onRemoveTrack)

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
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = stringResource(R.string.queue_sheet_title).asShurHeadline(spec),
                        style = MaterialTheme.typography.headlineMedium,
                        color = colors.onSurface
                    )
                    Text(
                        text = TimeFormatter.formatDuration(totalDurationSeconds, spec.flags.zeroPaddedTime),
                        style = type.monoMedium,
                        color = colors.onSurfaceVariant
                    )
                }

                if (tracks.isNotEmpty()) {
                    Row(
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .clip(CircleShape)
                            .background(colors.accent)
                            .clickable(onClick = safePlayAll)
                            .padding(horizontal = 16.dp)
                            .testTag("queue_sheet_play_all_button"),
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
                            text = stringResource(R.string.queue_sheet_play_all),
                            style = MaterialTheme.typography.labelLarge,
                            color = colors.onAccent
                        )
                    }
                }
            }

            if (tracks.isEmpty()) {
                Text(
                    text = stringResource(R.string.focus_queue_empty),
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 24.dp)
                )
            } else {
                LazyColumn(modifier = Modifier.fillMaxWidth()) {
                    items(
                        items = tracks,
                        key = { it.id },
                        contentType = { "calm_queue_sheet_track" }
                    ) { track ->
                        val isActive = track.id == currentTrackId
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { safeSelectTrack(track.id) }
                                .padding(vertical = 10.dp),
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
                                    size = 48.dp,
                                    asVinylLabel = spec.flags.vinylArtwork && isActive
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = track.title,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = if (isActive) colors.accentText else colors.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = track.subtitle(spec.flags.isRetro),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = colors.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            Text(
                                text = TimeFormatter.formatDuration(track.durationSeconds, spec.flags.zeroPaddedTime),
                                style = type.monoMedium,
                                color = if (isActive) colors.accentText else colors.onSurfaceVariant
                            )
                            IconButton(onClick = { safeRemoveTrack(track.id) }) {
                                Icon(
                                    imageVector = Icons.Outlined.Close,
                                    contentDescription = stringResource(R.string.queue_sheet_remove),
                                    tint = colors.onSurfaceVariant,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                        HorizontalDivider(thickness = 1.dp, color = colors.outlineVariant)
                    }
                }
            }
        }
    }
}
