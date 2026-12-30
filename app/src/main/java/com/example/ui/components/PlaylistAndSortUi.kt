package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.PlaylistAdd
import androidx.compose.material.icons.automirrored.filled.QueueMusic
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.model.Track
import com.example.core.state.LibrarySortConfig
import com.example.core.state.LibrarySortOption
import com.example.core.state.PlaylistEngine
import com.example.core.state.TimeFormatter
import com.example.core.state.UserPlaylist
import com.example.online.YouTubeAudioSource
import com.example.ui.theme.ShurDesign

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LibrarySortBottomSheet(
    sortConfig: LibrarySortConfig,
    onSelectOption: (LibrarySortOption) -> Unit,
    onSelectDirection: (Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = ShurDesign.colors
    val spec = ShurDesign.spec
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
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "Sort library",
                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                color = colors.onSurface
            )

            // Direction toggle row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                DirectionChip(
                    label = "Ascending",
                    icon = Icons.Filled.ArrowUpward,
                    selected = sortConfig.ascending,
                    onClick = { onSelectDirection(true) },
                    testTag = "sort_direction_asc",
                    modifier = Modifier.weight(1f)
                )
                DirectionChip(
                    label = "Descending",
                    icon = Icons.Filled.ArrowDownward,
                    selected = !sortConfig.ascending,
                    onClick = { onSelectDirection(false) },
                    testTag = "sort_direction_desc",
                    modifier = Modifier.weight(1f)
                )
            }

            HorizontalDivider(color = colors.outlineVariant)

            LibrarySortOption.entries.forEach { option ->
                val selected = sortConfig.option == option
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 52.dp)
                        .clip(itemShape)
                        .background(if (selected) colors.accentContainer else colors.surfaceContainerLow)
                        .clickable {
                            onSelectOption(option)
                            onDismiss()
                        }
                        .padding(horizontal = 14.dp, vertical = 10.dp)
                        .testTag("sort_option_${option.name.lowercase()}"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = option.label,
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                        ),
                        color = if (selected) colors.accentText else colors.onSurface
                    )
                    if (selected) {
                        Icon(
                            imageVector = Icons.Filled.Check,
                            contentDescription = null,
                            tint = colors.accent,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DirectionChip(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier
) {
    val colors = ShurDesign.colors
    Row(
        modifier = modifier
            .heightIn(min = 48.dp)
            .clip(CircleShape)
            .background(if (selected) colors.accent else colors.surfaceContainer)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp)
            .testTag(testTag),
        horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (selected) colors.onAccent else colors.onSurfaceVariant,
            modifier = Modifier.size(16.dp)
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
fun PlaylistNameDialog(
    title: String,
    confirmLabel: String,
    initialName: String = "",
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = ShurDesign.colors
    var name by remember(initialName) { mutableStateOf(initialName) }
    val valid = PlaylistEngine.isValidName(name)

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.surfaceContainerLow,
        title = {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                color = colors.onSurface
            )
        },
        text = {
            OutlinedTextField(
                value = name,
                onValueChange = { if (it.length <= PlaylistEngine.MAX_NAME_LENGTH) name = it },
                placeholder = { Text("Playlist name") },
                singleLine = true,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = colors.accent,
                    unfocusedBorderColor = colors.outlineVariant,
                    focusedTextColor = colors.onSurface,
                    unfocusedTextColor = colors.onSurface,
                    cursorColor = colors.accent
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("playlist_name_input")
            )
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = colors.onSurfaceVariant)
            }
        },
        confirmButton = {
            TextButton(
                enabled = valid,
                onClick = {
                    onConfirm(PlaylistEngine.normalizeName(name))
                    onDismiss()
                },
                modifier = Modifier.testTag("playlist_name_confirm_button")
            ) {
                Text(confirmLabel, color = if (valid) colors.accent else colors.onSurfaceVariant)
            }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlaylistPickerBottomSheet(
    track: Track,
    playlists: List<UserPlaylist>,
    onAddToPlaylist: (String, Track) -> Unit,
    onCreatePlaylist: (String, ((String) -> Unit)?) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = ShurDesign.colors
    val spec = ShurDesign.spec
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var showCreateDialog by remember { mutableStateOf(false) }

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
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "Add to playlist",
                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                color = colors.onSurface
            )
            Text(
                text = "${track.title} · ${track.artist}",
                style = MaterialTheme.typography.bodyMedium,
                color = colors.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .clip(RoundedCornerShape(spec.shapes.smallRadiusDp.dp))
                    .background(colors.accentContainer)
                    .clickable { showCreateDialog = true }
                    .padding(horizontal = 14.dp)
                    .testTag("picker_new_playlist_button"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.Add,
                    contentDescription = null,
                    tint = colors.accent,
                    modifier = Modifier.size(20.dp)
                )
                Text(
                    text = "New playlist",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                    color = colors.accentText
                )
            }

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 320.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                items(
                    items = playlists,
                    key = { it.id },
                    contentType = { "playlist_picker_row" }
                ) { playlist ->
                    val alreadyAdded = playlist.containsTrack(track.id)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 52.dp)
                            .clip(RoundedCornerShape(spec.shapes.smallRadiusDp.dp))
                            .background(colors.surfaceContainer)
                            .clickable {
                                onAddToPlaylist(playlist.id, track)
                                onDismiss()
                            }
                            .padding(horizontal = 14.dp, vertical = 10.dp)
                            .testTag("picker_playlist_${playlist.id}"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            imageVector = if (playlist.isSystem) Icons.Filled.Bookmark else Icons.AutoMirrored.Filled.QueueMusic,
                            contentDescription = null,
                            tint = if (playlist.isSystem || alreadyAdded) colors.accent else colors.onSurfaceVariant,
                            modifier = Modifier.size(20.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = playlist.name,
                                style = MaterialTheme.typography.titleMedium,
                                color = colors.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${playlist.trackCount} songs",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.onSurfaceVariant
                            )
                        }
                        if (alreadyAdded) {
                            Icon(
                                imageVector = Icons.Filled.Check,
                                contentDescription = "Already added",
                                tint = colors.accent,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }
        }
    }

    if (showCreateDialog) {
        PlaylistNameDialog(
            title = "New playlist",
            confirmLabel = "Create",
            onConfirm = { newName ->
                onCreatePlaylist(newName) { newId ->
                    onAddToPlaylist(newId, track)
                    onDismiss()
                }
            },
            onDismiss = { showCreateDialog = false }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddSongsToPlaylistSheet(
    playlist: UserPlaylist,
    localTracks: List<Track>,
    onlineTracks: List<Track>,
    onAddTrack: (String, Track) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = ShurDesign.colors
    val spec = ShurDesign.spec
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var showYouTube by remember { mutableStateOf(false) }
    var search by remember { mutableStateOf("") }

    val candidatePool = remember(showYouTube, localTracks, onlineTracks, search) {
        val base = if (showYouTube) onlineTracks else localTracks
        val q = search.trim().lowercase()
        if (q.isEmpty()) base
        else base.filter {
            it.title.lowercase().contains(q) || it.artist.lowercase().contains(q)
        }
    }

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
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Add to ${playlist.name}",
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    color = colors.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Filled.Close, contentDescription = "Close", tint = colors.onSurfaceVariant)
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .clip(CircleShape)
                        .background(if (!showYouTube) colors.accent else colors.surfaceContainer)
                        .clickable { showYouTube = false }
                        .padding(horizontal = 16.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Local (${localTracks.size})",
                        style = MaterialTheme.typography.labelLarge,
                        color = if (!showYouTube) colors.onAccent else colors.onSurfaceVariant
                    )
                }
                Box(
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .clip(CircleShape)
                        .background(if (showYouTube) colors.accent else colors.surfaceContainer)
                        .clickable { showYouTube = true }
                        .padding(horizontal = 16.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "YouTube (${onlineTracks.size})",
                        style = MaterialTheme.typography.labelLarge,
                        color = if (showYouTube) colors.onAccent else colors.onSurfaceVariant
                    )
                }
            }

            OutlinedTextField(
                value = search,
                onValueChange = { search = it },
                placeholder = { Text("Filter songs") },
                singleLine = true,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = colors.accent,
                    unfocusedBorderColor = colors.outlineVariant,
                    focusedTextColor = colors.onSurface,
                    unfocusedTextColor = colors.onSurface,
                    cursorColor = colors.accent
                ),
                modifier = Modifier.fillMaxWidth()
            )

            if (candidatePool.isEmpty()) {
                Text(
                    text = if (showYouTube) {
                        "Search or play YouTube songs on the Online tab, or add them from there."
                    } else {
                        "No matching local songs."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 24.dp)
                )
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 360.dp)
                ) {
                    items(
                        items = candidatePool,
                        key = { it.id },
                        contentType = { "add_song_row" }
                    ) { track ->
                        val added = playlist.containsTrack(track.id)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 56.dp)
                                .clickable(enabled = !added) { onAddTrack(playlist.id, track) }
                                .padding(vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            ThumbnailArtwork(
                                albumArtUri = track.albumArtUri,
                                contentDescription = track.title,
                                size = 44.dp,
                                asVinylLabel = false
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = track.title,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = colors.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = track.artist,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            if (added) {
                                Icon(
                                    imageVector = Icons.Filled.Check,
                                    contentDescription = "Added",
                                    tint = colors.accent,
                                    modifier = Modifier.size(20.dp)
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.PlaylistAdd,
                                    contentDescription = "Add song",
                                    tint = colors.onSurfaceVariant,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }
                        HorizontalDivider(color = colors.outlineVariant)
                    }
                }
            }
        }
    }
}

@Composable
fun PlaylistCard(
    playlist: UserPlaylist,
    onOpen: () -> Unit,
    onPlay: () -> Unit,
    onShuffle: () -> Unit,
    onRename: () -> Unit,
    onDelete: () -> Unit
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
            .clickable(onClick = onOpen)
            .padding(14.dp)
            .testTag("playlist_card_${playlist.id}"),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(RoundedCornerShape(spec.shapes.smallRadiusDp.dp))
                    .background(if (playlist.isSystem) colors.accentContainer else colors.surfaceContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (playlist.isSystem) Icons.Filled.Bookmark else Icons.AutoMirrored.Filled.QueueMusic,
                    contentDescription = null,
                    tint = if (playlist.isSystem) colors.accent else colors.onSurface,
                    modifier = Modifier.size(24.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = playlist.name,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = colors.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                val countLabel = if (playlist.trackCount == 1) "1 song" else "${playlist.trackCount} songs"
                val meta = if (playlist.hasOnlineTracks && playlist.localCount > 0) {
                    "$countLabel · ${playlist.localCount} local, ${playlist.onlineCount} YouTube"
                } else if (playlist.hasOnlineTracks) {
                    "$countLabel · YouTube"
                } else {
                    "$countLabel · ${TimeFormatter.formatDuration(playlist.totalDurationSeconds)}"
                }
                Text(
                    text = meta,
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (!playlist.isSystem) {
                IconButton(
                    onClick = onRename,
                    modifier = Modifier.testTag("playlist_rename_${playlist.id}")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Edit,
                        contentDescription = "Rename playlist",
                        tint = colors.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                }
                IconButton(
                    onClick = onDelete,
                    modifier = Modifier.testTag("playlist_delete_${playlist.id}")
                ) {
                    Icon(
                        imageVector = Icons.Filled.DeleteOutline,
                        contentDescription = "Delete playlist",
                        tint = colors.onSurfaceVariant,
                        modifier = Modifier.size(19.dp)
                    )
                }
            }
        }

        if (playlist.tracks.isNotEmpty()) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .clip(CircleShape)
                        .background(colors.accent)
                        .clickable(onClick = onPlay)
                        .padding(horizontal = 16.dp)
                        .testTag("playlist_play_${playlist.id}"),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Filled.PlayArrow,
                        contentDescription = null,
                        tint = colors.onAccent,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "Play",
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
                        .border(1.dp, colors.outlineVariant, CircleShape)
                        .clickable(onClick = onShuffle)
                        .padding(horizontal = 16.dp)
                        .testTag("playlist_shuffle_${playlist.id}"),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Filled.Shuffle,
                        contentDescription = null,
                        tint = colors.onSurface,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "Shuffle",
                        style = MaterialTheme.typography.labelLarge,
                        color = colors.onSurface,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@Composable
fun PlaylistTrackReorderRow(
    track: Track,
    index: Int,
    totalCount: Int,
    isActive: Boolean,
    onPlay: () -> Unit,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onRemove: () -> Unit
) {
    val colors = ShurDesign.colors
    val type = ShurDesign.type
    val isOnline = YouTubeAudioSource.isYouTubeTrack(track.id)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 64.dp)
            .clickable(onClick = onPlay)
            .padding(vertical = 8.dp)
            .testTag("playlist_track_row_${track.id}"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        ThumbnailArtwork(
            albumArtUri = track.albumArtUri,
            contentDescription = "${track.title} artwork",
            size = 44.dp,
            asVinylLabel = false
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
                text = if (isOnline) "${track.artist} · YouTube" else track.artist,
                style = MaterialTheme.typography.bodySmall,
                color = colors.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        IconButton(
            onClick = onMoveUp,
            enabled = index > 0,
            modifier = Modifier.testTag("playlist_move_up_${track.id}")
        ) {
            Icon(
                imageVector = Icons.Filled.KeyboardArrowUp,
                contentDescription = "Move up",
                tint = if (index > 0) colors.onSurfaceVariant else colors.outlineVariant,
                modifier = Modifier.size(20.dp)
            )
        }
        IconButton(
            onClick = onMoveDown,
            enabled = index < totalCount - 1,
            modifier = Modifier.testTag("playlist_move_down_${track.id}")
        ) {
            Icon(
                imageVector = Icons.Filled.KeyboardArrowDown,
                contentDescription = "Move down",
                tint = if (index < totalCount - 1) colors.onSurfaceVariant else colors.outlineVariant,
                modifier = Modifier.size(20.dp)
            )
        }
        IconButton(
            onClick = onRemove,
            modifier = Modifier.testTag("playlist_remove_${track.id}")
        ) {
            Icon(
                imageVector = Icons.Filled.Close,
                contentDescription = "Remove from playlist",
                tint = colors.onSurfaceVariant,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}
