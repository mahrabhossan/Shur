package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.Spa
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.model.AlbumGroup
import com.example.core.model.FolderGroup
import com.example.core.model.Track
import com.example.core.state.FilteredLibraryCatalog
import com.example.core.state.LibraryAnalysisProgress
import com.example.core.state.LibraryFilter
import com.example.core.state.LibraryLoadState
import com.example.core.state.LibraryTab
import com.example.core.state.TimeFormatter
import com.example.core.state.TrackAudioFeatures
import com.example.ui.components.AlbumArtworkImage
import com.example.ui.components.ThumbnailArtwork
import com.example.ui.components.rememberThrottledAction
import com.example.ui.theme.ShurDesign
import com.example.ui.theme.asShurHeadline

@Composable
fun LibraryScreen(
    tracks: List<Track>,
    loadState: LibraryLoadState,
    currentTrackId: String?,
    searchQuery: String,
    selectedTab: LibraryTab,
    audioFeatures: Map<String, TrackAudioFeatures>,
    analysisProgress: LibraryAnalysisProgress,
    onSearchQueryChange: (String) -> Unit,
    onTabSelected: (LibraryTab) -> Unit,
    onTrackClick: (Track, List<Track>) -> Unit,
    onShuffleAll: () -> Unit,
    onPlayCalmQueue: () -> Unit,
    onRequestPermission: () -> Unit,
    onOpenSettings: () -> Unit,
    onRescan: () -> Unit,
    onOpenStats: () -> Unit,
    modifier: Modifier = Modifier,
    catalog: FilteredLibraryCatalog = LibraryFilter.buildCatalog(tracks, searchQuery)
) {
    val colors = ShurDesign.colors
    val spec = ShurDesign.spec
    val type = ShurDesign.type

    val filteredTracks = catalog.tracks
    val albums = catalog.albums
    val folders = catalog.folders
    val albumRows = remember(albums) { albums.chunked(2) }

    val safeOpenStats = rememberThrottledAction(onAction = onOpenStats)
    val safeRescan = rememberThrottledAction(onAction = onRescan)
    val safeShuffleAll = rememberThrottledAction(onAction = onShuffleAll)
    val safePlayCalmQueue = rememberThrottledAction(onAction = onPlayCalmQueue)
    val safeRequestPermission = rememberThrottledAction(onAction = onRequestPermission)
    val safeOpenSettings = rememberThrottledAction(onAction = onOpenSettings)
    val safeTrackClick = rememberThrottledAction<Pair<Track, List<Track>>>(cooldownMs = 300L) { (track, queue) ->
        onTrackClick(track, queue)
    }

    val subtitle = when (loadState) {
        LibraryLoadState.CHECKING_PERMISSION,
        LibraryLoadState.PERMISSION_REQUIRED,
        LibraryLoadState.PERMISSION_DENIED -> stringResource(
            if (spec.flags.monoSubtitles) R.string.library_subtitle_retro_offline
            else R.string.library_subtitle_offline
        )

        LibraryLoadState.LOADING -> stringResource(R.string.library_loading)

        LibraryLoadState.LOADED -> when (tracks.size) {
            1 -> stringResource(
                if (spec.flags.monoSubtitles) R.string.library_subtitle_one_retro
                else R.string.library_subtitle_one_minimal
            )

            else -> stringResource(
                if (spec.flags.monoSubtitles) R.string.library_subtitle_retro
                else R.string.library_subtitle_minimal,
                tracks.size
            )
        }
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(colors.surface),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 24.dp, bottom = 20.dp)
    ) {
        // Header
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = stringResource(R.string.library_title).asShurHeadline(spec),
                        style = MaterialTheme.typography.headlineLarge,
                        color = colors.onSurface
                    )
                    Text(
                        text = subtitle,
                        style = if (spec.flags.monoSubtitles) type.monoMedium else MaterialTheme.typography.bodyMedium,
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
                            .background(colors.surfaceContainer)
                            .then(
                                if (spec.flags.outlinedControls) {
                                    Modifier.border(1.dp, colors.outlineVariant, CircleShape)
                                } else {
                                    Modifier
                                }
                            )
                            .clickable(onClick = safeOpenStats)
                            .testTag("library_stats_button"),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.BarChart,
                            contentDescription = stringResource(R.string.stats_open_desc),
                            tint = colors.accent,
                            modifier = Modifier.size(22.dp)
                        )
                    }

                    if (loadState == LibraryLoadState.LOADED || loadState == LibraryLoadState.LOADING) {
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
                                .clickable(enabled = loadState != LibraryLoadState.LOADING, onClick = safeRescan)
                                .testTag("library_rescan_icon_button"),
                            contentAlignment = Alignment.Center
                        ) {
                            if (loadState == LibraryLoadState.LOADING) {
                                CircularProgressIndicator(
                                    color = colors.accent,
                                    strokeWidth = 2.dp,
                                    modifier = Modifier.size(18.dp)
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Filled.Refresh,
                                    contentDescription = stringResource(R.string.library_rescan_desc),
                                    tint = colors.onSurface,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }

                        if (tracks.isNotEmpty()) {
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
                                    .clickable(onClick = safeShuffleAll)
                                    .testTag("library_shuffle_button"),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Shuffle,
                                    contentDescription = stringResource(R.string.library_shuffle_desc),
                                    tint = colors.onSurface,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(24.dp))
        }

        when (loadState) {
            LibraryLoadState.CHECKING_PERMISSION,
            LibraryLoadState.PERMISSION_REQUIRED -> {
                item(key = "perm_required", contentType = "status_card") {
                    PermissionPromptCard(
                        denied = false,
                        onPrimaryAction = safeRequestPermission,
                        onOpenSettings = safeOpenSettings
                    )
                }
            }

            LibraryLoadState.PERMISSION_DENIED -> {
                item(key = "perm_denied", contentType = "status_card") {
                    PermissionPromptCard(
                        denied = true,
                        onPrimaryAction = safeRequestPermission,
                        onOpenSettings = safeOpenSettings
                    )
                }
            }

            LibraryLoadState.LOADING -> {
                item(key = "library_loading", contentType = "loading_card") {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 64.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        CircularProgressIndicator(
                            color = colors.accent,
                            strokeWidth = 3.dp
                        )
                        Text(
                            text = stringResource(R.string.library_loading),
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.onSurfaceVariant
                        )
                    }
                }
            }

            LibraryLoadState.LOADED -> {
                if (tracks.isEmpty()) {
                    item(key = "library_empty", contentType = "status_card") {
                        EmptyLibraryCard(onRescan = safeRescan)
                    }
                } else {
                    // Search Bar
                    item(key = "library_search", contentType = "search_bar") {
                        val searchBg = if (spec.flags.isRetro) colors.surfaceContainerLowest else colors.surfaceContainer
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .clip(CircleShape)
                                .background(searchBg)
                                .border(1.dp, colors.outlineVariant, CircleShape)
                                .padding(start = 16.dp, end = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Search,
                                contentDescription = null,
                                tint = colors.onSurfaceVariant,
                                modifier = Modifier.size(22.dp)
                            )
                            Box(modifier = Modifier.weight(1f)) {
                                if (searchQuery.isEmpty()) {
                                    Text(
                                        text = stringResource(
                                            if (spec.flags.isRetro) R.string.library_search_hint_retro
                                            else R.string.library_search_hint_minimal
                                        ),
                                        style = MaterialTheme.typography.bodyLarge,
                                        color = colors.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                BasicTextField(
                                    value = searchQuery,
                                    onValueChange = onSearchQueryChange,
                                    singleLine = true,
                                    textStyle = MaterialTheme.typography.bodyLarge.copy(color = colors.onSurface),
                                    cursorBrush = SolidColor(colors.accent),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("library_search_input")
                                )
                            }
                            AnimatedVisibility(
                                visible = searchQuery.isNotEmpty(),
                                enter = fadeIn(animationSpec = tween(140)),
                                exit = fadeOut(animationSpec = tween(120))
                            ) {
                                IconButton(onClick = { onSearchQueryChange("") }) {
                                    Icon(
                                        imageVector = Icons.Outlined.Close,
                                        contentDescription = "Clear search",
                                        tint = colors.onSurfaceVariant,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                        Spacer(Modifier.height(20.dp))
                    }

                    // Filter Tabs
                    item(key = "library_tabs", contentType = "filter_tabs") {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            val tabs = remember {
                                listOf(
                                    LibraryTab.SONGS to R.string.library_tab_songs,
                                    LibraryTab.ALBUMS to R.string.library_tab_albums,
                                    LibraryTab.FOLDERS to R.string.library_tab_folders
                                )
                            }
                            tabs.forEach { (tab, labelRes) ->
                                val selected = selectedTab == tab
                                val bgColor by animateColorAsState(
                                    targetValue = if (selected) colors.accent else colors.surfaceContainer,
                                    animationSpec = tween(160),
                                    label = "tab_bg_${tab.name}"
                                )
                                val contentColor by animateColorAsState(
                                    targetValue = if (selected) colors.onAccent else colors.onSurfaceVariant,
                                    animationSpec = tween(160),
                                    label = "tab_fg_${tab.name}"
                                )
                                Box(
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .clip(CircleShape)
                                        .background(bgColor)
                                        .then(
                                            if (!selected && spec.flags.outlinedControls) {
                                                Modifier.border(1.dp, colors.outlineVariant, CircleShape)
                                            } else {
                                                Modifier
                                            }
                                        )
                                        .clickable { onTabSelected(tab) }
                                        .padding(horizontal = 18.dp)
                                        .testTag("library_tab_${tab.name.lowercase()}"),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = stringResource(labelRes),
                                        style = MaterialTheme.typography.labelLarge,
                                        color = contentColor
                                    )
                                }
                            }
                        }
                        Spacer(Modifier.height(14.dp))
                    }

                    // Background Analysis Status + One-tap Calm Queue
                    item(key = "library_analysis_banner", contentType = "analysis_banner") {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(spec.shapes.smallRadiusDp.dp))
                                .background(colors.surfaceContainerLow)
                                .border(1.dp, colors.outlineVariant, RoundedCornerShape(spec.shapes.smallRadiusDp.dp))
                                .padding(start = 14.dp, end = 8.dp, top = 6.dp, bottom = 6.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = if (analysisProgress.isRunning) {
                                    stringResource(
                                        R.string.library_analysis_running,
                                        analysisProgress.analyzedCount,
                                        analysisProgress.totalCount.coerceAtLeast(tracks.size)
                                    )
                                } else {
                                    stringResource(
                                        R.string.library_analysis_ready,
                                        audioFeatures.size.coerceAtMost(tracks.size)
                                    )
                                },
                                style = if (spec.flags.monoSubtitles) type.monoMedium else MaterialTheme.typography.bodySmall,
                                color = colors.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("library_analysis_status")
                            )
                            Spacer(Modifier.size(8.dp))
                            Row(
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .clip(CircleShape)
                                    .background(colors.accent)
                                    .clickable(onClick = safePlayCalmQueue)
                                    .padding(horizontal = 14.dp)
                                    .testTag("library_calm_queue_button"),
                                horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Spa,
                                    contentDescription = null,
                                    tint = colors.onAccent,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = stringResource(R.string.library_calm_queue_button),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = colors.onAccent,
                                    maxLines = 1
                                )
                            }
                        }
                        Spacer(Modifier.height(12.dp))
                    }

                    // Content by Tab
                    when (selectedTab) {
                        LibraryTab.SONGS -> {
                            if (filteredTracks.isEmpty()) {
                                item(key = "empty_search_songs", contentType = "empty_search") { EmptySearchState() }
                            } else {
                                items(
                                    items = filteredTracks,
                                    key = { it.id },
                                    contentType = { "track_row" }
                                ) { track ->
                                    val isActive = track.id == currentTrackId
                                    TrackListRow(
                                        track = track,
                                        features = audioFeatures[track.id],
                                        isActive = isActive,
                                        onClick = { safeTrackClick(track to filteredTracks) }
                                    )
                                    HorizontalDivider(thickness = 1.dp, color = colors.outlineVariant)
                                }
                            }
                        }

                        LibraryTab.ALBUMS -> {
                            if (albumRows.isEmpty()) {
                                item(key = "empty_search_albums", contentType = "empty_search") { EmptySearchState() }
                            } else {
                                items(
                                    items = albumRows,
                                    key = { row -> row.joinToString("|") { "${it.name}_${it.artist}" } },
                                    contentType = { "album_row" }
                                ) { rowAlbums ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(bottom = 14.dp),
                                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        rowAlbums.forEach { album ->
                                            AlbumCard(
                                                album = album,
                                                onClick = {
                                                    album.tracks.firstOrNull()?.let { first ->
                                                        safeTrackClick(first to album.tracks)
                                                    }
                                                },
                                                modifier = Modifier.weight(1f)
                                            )
                                        }
                                        if (rowAlbums.size == 1) {
                                            Spacer(Modifier.weight(1f))
                                        }
                                    }
                                }
                            }
                        }

                        LibraryTab.FOLDERS -> {
                            if (folders.isEmpty()) {
                                item(key = "empty_search_folders", contentType = "empty_search") { EmptySearchState() }
                            } else {
                                items(
                                    items = folders,
                                    key = { it.name },
                                    contentType = { "folder_row" }
                                ) { folder ->
                                    FolderRow(
                                        folder = folder,
                                        onClick = {
                                            folder.tracks.firstOrNull()?.let { first ->
                                                safeTrackClick(first to folder.tracks)
                                            }
                                        }
                                    )
                                    HorizontalDivider(thickness = 1.dp, color = colors.outlineVariant)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PermissionPromptCard(
    denied: Boolean,
    onPrimaryAction: () -> Unit,
    onOpenSettings: () -> Unit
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
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Box(
            modifier = Modifier
                .size(64.dp)
                .clip(CircleShape)
                .background(colors.surfaceContainer)
                .border(1.dp, colors.outlineVariant, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = if (denied) Icons.Outlined.Lock else Icons.Filled.LibraryMusic,
                contentDescription = null,
                tint = colors.accent,
                modifier = Modifier.size(30.dp)
            )
        }

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = stringResource(
                    if (denied) R.string.library_permission_denied_title
                    else R.string.library_permission_title
                ).asShurHeadline(spec),
                style = MaterialTheme.typography.headlineMedium,
                color = colors.onSurface,
                textAlign = TextAlign.Center
            )
            Text(
                text = stringResource(
                    if (denied) R.string.library_permission_denied_body
                    else R.string.library_permission_body
                ),
                style = MaterialTheme.typography.bodyMedium,
                color = colors.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
        }

        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .clip(CircleShape)
                    .background(colors.accent)
                    .clickable(onClick = onPrimaryAction)
                    .padding(horizontal = 20.dp)
                    .testTag(if (denied) "library_retry_permission_button" else "library_grant_permission_button"),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(
                        if (denied) R.string.library_permission_try_again
                        else R.string.library_permission_allow
                    ),
                    style = MaterialTheme.typography.labelLarge,
                    color = colors.onAccent
                )
            }

            if (denied) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .clip(CircleShape)
                        .background(colors.surfaceContainer)
                        .border(1.dp, colors.outlineVariant, CircleShape)
                        .clickable(onClick = onOpenSettings)
                        .padding(horizontal = 20.dp)
                        .testTag("library_open_settings_button"),
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Filled.Settings,
                        contentDescription = null,
                        tint = colors.onSurface,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = stringResource(R.string.library_open_settings),
                        style = MaterialTheme.typography.labelLarge,
                        color = colors.onSurface
                    )
                }
            }
        }
    }
}

@Composable
private fun EmptyLibraryCard(onRescan: () -> Unit) {
    val colors = ShurDesign.colors
    val spec = ShurDesign.spec
    val cardShape = RoundedCornerShape(spec.shapes.mediumRadiusDp.dp)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(cardShape)
            .background(colors.surfaceContainerLow)
            .border(1.dp, colors.outlineVariant, cardShape)
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Box(
            modifier = Modifier
                .size(64.dp)
                .clip(CircleShape)
                .background(colors.surfaceContainer)
                .border(1.dp, colors.outlineVariant, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Filled.MusicNote,
                contentDescription = null,
                tint = colors.accent,
                modifier = Modifier.size(30.dp)
            )
        }

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = stringResource(R.string.library_empty_title).asShurHeadline(spec),
                style = MaterialTheme.typography.headlineMedium,
                color = colors.onSurface,
                textAlign = TextAlign.Center
            )
            Text(
                text = stringResource(R.string.library_empty_body),
                style = MaterialTheme.typography.bodyMedium,
                color = colors.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .clip(CircleShape)
                .background(colors.accent)
                .clickable(onClick = onRescan)
                .padding(horizontal = 20.dp)
                .testTag("library_rescan_button"),
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Filled.Refresh,
                contentDescription = null,
                tint = colors.onAccent,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = stringResource(R.string.library_rescan),
                style = MaterialTheme.typography.labelLarge,
                color = colors.onAccent
            )
        }
    }
}

@Composable
private fun TrackListRow(
    track: Track,
    features: TrackAudioFeatures?,
    isActive: Boolean,
    onClick: () -> Unit
) {
    val colors = ShurDesign.colors
    val spec = ShurDesign.spec
    val type = ShurDesign.type

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 68.dp)
            .clickable(onClick = onClick)
            .padding(vertical = 12.dp)
            .testTag("track_row_${track.id}"),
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
                contentDescription = "${track.title} album cover",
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
                    text = track.subtitle(isRetro = spec.flags.isRetro),
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (features != null) {
                    Text(
                        text = features.summary(),
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isActive) colors.accentText else colors.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
        Spacer(Modifier.size(12.dp))
        Text(
            text = TimeFormatter.formatDuration(track.durationSeconds),
            style = type.monoMedium,
            color = if (isActive) colors.accentText else colors.onSurfaceVariant
        )
    }
}

@Composable
private fun AlbumCard(
    album: AlbumGroup,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = ShurDesign.colors
    val shapes = ShurDesign.spec.shapes
    val shape = RoundedCornerShape(shapes.mediumRadiusDp.dp)

    Column(
        modifier = modifier
            .clip(shape)
            .background(colors.surfaceContainerLow)
            .border(1.dp, colors.outlineVariant, shape)
            .clickable(onClick = onClick)
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .clip(RoundedCornerShape(shapes.smallRadiusDp.dp))
        ) {
            AlbumArtworkImage(
                albumArtUri = album.albumArtUri,
                contentDescription = "${album.name} album art",
                modifier = Modifier.fillMaxSize()
            )
        }
        Column {
            Text(
                text = album.name,
                style = MaterialTheme.typography.titleMedium,
                color = colors.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = if (album.year > 0) "${album.artist} · ${album.year}" else album.artist,
                style = MaterialTheme.typography.bodyMedium,
                color = colors.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun FolderRow(
    folder: FolderGroup,
    onClick: () -> Unit
) {
    val colors = ShurDesign.colors
    val type = ShurDesign.type

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 68.dp)
            .clickable(onClick = onClick)
            .padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(RoundedCornerShape(ShurDesign.spec.shapes.smallRadiusDp.dp))
                    .background(colors.surfaceContainer)
                    .border(1.dp, colors.outlineVariant, RoundedCornerShape(ShurDesign.spec.shapes.smallRadiusDp.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Filled.Folder,
                    contentDescription = folder.name,
                    tint = colors.accent,
                    modifier = Modifier.size(24.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = folder.name,
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${folder.tracks.size} ${if (folder.tracks.size == 1) "track" else "tracks"}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        Text(
            text = TimeFormatter.formatDuration(folder.totalDurationSeconds),
            style = type.monoMedium,
            color = colors.onSurfaceVariant
        )
    }
}

@Composable
private fun EmptySearchState() {
    val colors = ShurDesign.colors
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 48.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Icon(
            imageVector = Icons.Filled.MusicNote,
            contentDescription = null,
            tint = colors.onSurfaceVariant,
            modifier = Modifier.size(36.dp)
        )
        Text(
            text = stringResource(R.string.library_empty_search),
            style = MaterialTheme.typography.bodyMedium,
            color = colors.onSurfaceVariant
        )
    }
}
