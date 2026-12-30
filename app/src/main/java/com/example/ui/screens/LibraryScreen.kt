package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.PlaylistAdd
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.Spa
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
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
import com.example.core.state.LibrarySortConfig
import com.example.core.state.LibrarySortOption
import com.example.core.state.LibraryTab
import com.example.core.state.TimeFormatter
import com.example.core.state.TrackAudioFeatures
import com.example.core.state.UserPlaylist
import com.example.ui.components.AddSongsToPlaylistSheet
import com.example.ui.components.AlbumArtworkImage
import com.example.ui.components.LibrarySortBottomSheet
import com.example.ui.components.PlaylistCard
import com.example.ui.components.PlaylistNameDialog
import com.example.ui.components.PlaylistPickerBottomSheet
import com.example.ui.components.PlaylistTrackReorderRow
import com.example.ui.components.ThumbnailArtwork
import com.example.ui.components.rememberThrottledAction
import com.example.ui.theme.ShurDesign
import com.example.ui.theme.asShurHeadline
import com.example.ui.theme.forText

@OptIn(ExperimentalLayoutApi::class)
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
    catalog: FilteredLibraryCatalog = LibraryFilter.buildCatalog(tracks, searchQuery),
    sortConfig: LibrarySortConfig = LibrarySortConfig(),
    playlists: List<UserPlaylist> = emptyList(),
    savedOnlineTracks: List<Track> = emptyList(),
    onSelectSortOption: (LibrarySortOption) -> Unit = {},
    onSelectSortDirection: (Boolean) -> Unit = {},
    onCreatePlaylist: (String, ((String) -> Unit)?) -> Unit = { _, _ -> },
    onRenamePlaylist: (String, String) -> Unit = { _, _ -> },
    onDeletePlaylist: (String) -> Unit = {},
    onAddTrackToPlaylist: (String, Track) -> Unit = { _, _ -> },
    onRemoveTrackFromPlaylist: (String, String) -> Unit = { _, _ -> },
    onMoveTrackInPlaylist: (String, Int, Int) -> Unit = { _, _, _ -> },
    onPlayPlaylist: (UserPlaylist, Int, Boolean) -> Unit = { _, _, _ -> }
) {
    val colors = ShurDesign.colors
    val spec = ShurDesign.spec
    val type = ShurDesign.type

    val filteredTracks = catalog.tracks
    val albums = catalog.albums
    val folders = catalog.folders
    val albumRows = remember(albums) { albums.chunked(2) }

    var showSortSheet by remember { mutableStateOf(false) }
    var showCreatePlaylistDialog by remember { mutableStateOf(false) }
    var renameTargetPlaylist by remember { mutableStateOf<UserPlaylist?>(null) }
    var deleteTargetPlaylist by remember { mutableStateOf<UserPlaylist?>(null) }
    var selectedPlaylistId by remember { mutableStateOf<String?>(null) }
    var pickerTrack by remember { mutableStateOf<Track?>(null) }
    var addSongsPlaylistId by remember { mutableStateOf<String?>(null) }

    val selectedPlaylist = remember(playlists, selectedPlaylistId) {
        selectedPlaylistId?.let { id -> playlists.firstOrNull { it.id == id } }
    }
    val addSongsPlaylist = remember(playlists, addSongsPlaylistId) {
        addSongsPlaylistId?.let { id -> playlists.firstOrNull { it.id == id } }
    }

    if (selectedTab == LibraryTab.PLAYLISTS && selectedPlaylist != null) {
        BackHandler { selectedPlaylistId = null }
    }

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
            .fillMaxSize(),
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
                if (tracks.isEmpty() && selectedTab != LibraryTab.PLAYLISTS) {
                    // Show tabs so users with YouTube-only playlists can still reach Playlists.
                    item(key = "library_tabs_empty", contentType = "filter_tabs") {
                        LibraryTabStrip(
                            selectedTab = selectedTab,
                            onTabSelected = { tab ->
                                if (tab != LibraryTab.PLAYLISTS) selectedPlaylistId = null
                                onTabSelected(tab)
                            }
                        )
                        Spacer(Modifier.height(14.dp))
                    }
                    item(key = "library_empty", contentType = "status_card") {
                        EmptyLibraryCard(onRescan = safeRescan)
                    }
                } else {
                    // Search Bar (shown for Songs, Albums, Folders)
                    if (selectedTab != LibraryTab.PLAYLISTS) {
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
                    }

                    // Filter Tabs (horizontally scrollable to include Playlists)
                    item(key = "library_tabs", contentType = "filter_tabs") {
                        LibraryTabStrip(
                            selectedTab = selectedTab,
                            onTabSelected = { tab ->
                                if (tab != LibraryTab.PLAYLISTS) selectedPlaylistId = null
                                onTabSelected(tab)
                            }
                        )
                        Spacer(Modifier.height(14.dp))
                    }

                    // Background Analysis Status + One-tap Calm Queue (hidden on Playlists tab)
                    if (selectedTab != LibraryTab.PLAYLISTS && tracks.isNotEmpty()) {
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
                    }

                    // Content by Tab
                    when (selectedTab) {
                        LibraryTab.SONGS -> {
                            item(key = "library_sort_row", contentType = "sort_bar") {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(bottom = 8.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "${filteredTracks.size} ${if (filteredTracks.size == 1) "song" else "songs"}",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = colors.onSurfaceVariant
                                    )
                                    Row(
                                        modifier = Modifier
                                            .heightIn(min = 48.dp)
                                            .clip(CircleShape)
                                            .background(colors.surfaceContainer)
                                            .border(1.dp, colors.outlineVariant, CircleShape)
                                            .clickable { showSortSheet = true }
                                            .padding(horizontal = 14.dp)
                                            .testTag("library_sort_button"),
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            imageVector = if (sortConfig.ascending) {
                                                Icons.Filled.ArrowUpward
                                            } else {
                                                Icons.Filled.ArrowDownward
                                            },
                                            contentDescription = null,
                                            tint = colors.accent,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Text(
                                            text = sortConfig.option.label,
                                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                            color = colors.onSurface,
                                            maxLines = 1
                                        )
                                    }
                                }
                            }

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
                                        onClick = { safeTrackClick(track to filteredTracks) },
                                        onAddToPlaylist = { pickerTrack = track }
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

                        LibraryTab.PLAYLISTS -> {
                            if (selectedPlaylist != null) {
                                item(key = "playlist_detail_header", contentType = "playlist_header") {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(bottom = 12.dp),
                                        verticalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            IconButton(
                                                onClick = { selectedPlaylistId = null },
                                                modifier = Modifier.testTag("playlist_detail_back_button")
                                            ) {
                                                Icon(
                                                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                                    contentDescription = "Back to playlists",
                                                    tint = colors.onSurface
                                                )
                                            }
                                            Icon(
                                                imageVector = if (selectedPlaylist.isSystem) Icons.Filled.Bookmark else Icons.Filled.LibraryMusic,
                                                contentDescription = null,
                                                tint = colors.accent,
                                                modifier = Modifier.size(22.dp)
                                            )
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = selectedPlaylist.name,
                                                    style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                                                    color = colors.onSurface,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                Text(
                                                    text = "${selectedPlaylist.trackCount} ${if (selectedPlaylist.trackCount == 1) "song" else "songs"}",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = colors.onSurfaceVariant
                                                )
                                            }
                                            if (!selectedPlaylist.isSystem) {
                                                IconButton(
                                                    onClick = { renameTargetPlaylist = selectedPlaylist },
                                                    modifier = Modifier.testTag("playlist_detail_rename_button")
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Filled.Edit,
                                                        contentDescription = "Rename playlist",
                                                        tint = colors.onSurfaceVariant
                                                    )
                                                }
                                                IconButton(
                                                    onClick = { deleteTargetPlaylist = selectedPlaylist },
                                                    modifier = Modifier.testTag("playlist_detail_delete_button")
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Filled.DeleteOutline,
                                                        contentDescription = "Delete playlist",
                                                        tint = colors.onSurfaceVariant
                                                    )
                                                }
                                            }
                                        }

                                        FlowRow(
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            verticalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Row(
                                                modifier = Modifier
                                                    .heightIn(min = 48.dp)
                                                    .clip(CircleShape)
                                                    .background(colors.accent)
                                                    .clickable(enabled = selectedPlaylist.tracks.isNotEmpty()) {
                                                        onPlayPlaylist(selectedPlaylist, 0, false)
                                                    }
                                                    .padding(horizontal = 16.dp)
                                                    .testTag("playlist_detail_play_button"),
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
                                                    .clickable(enabled = selectedPlaylist.tracks.isNotEmpty()) {
                                                        onPlayPlaylist(selectedPlaylist, 0, true)
                                                    }
                                                    .padding(horizontal = 16.dp)
                                                    .testTag("playlist_detail_shuffle_button"),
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
                                            Row(
                                                modifier = Modifier
                                                    .heightIn(min = 48.dp)
                                                    .clip(CircleShape)
                                                    .background(colors.surfaceContainer)
                                                    .border(1.dp, colors.outlineVariant, CircleShape)
                                                    .clickable { addSongsPlaylistId = selectedPlaylist.id }
                                                    .padding(horizontal = 16.dp)
                                                    .testTag("playlist_detail_add_songs_button"),
                                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Filled.Add,
                                                    contentDescription = null,
                                                    tint = colors.accent,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                                Text(
                                                    text = "Add songs",
                                                    style = MaterialTheme.typography.labelLarge,
                                                    color = colors.onSurface,
                                                    maxLines = 1
                                                )
                                            }
                                        }
                                    }
                                    HorizontalDivider(thickness = 1.dp, color = colors.outlineVariant)
                                }

                                if (selectedPlaylist.tracks.isEmpty()) {
                                    item(key = "playlist_detail_empty", contentType = "empty_playlist") {
                                        Column(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(vertical = 40.dp),
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Text(
                                                text = "No songs yet",
                                                style = MaterialTheme.typography.titleMedium,
                                                color = colors.onSurface
                                            )
                                            Text(
                                                text = "Tap Add songs above or add local and YouTube songs from Library, Online, or Now Playing.",
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = colors.onSurfaceVariant,
                                                textAlign = TextAlign.Center
                                            )
                                        }
                                    }
                                } else {
                                    itemsIndexed(
                                        items = selectedPlaylist.tracks,
                                        key = { _, item -> "${selectedPlaylist.id}_${item.id}" },
                                        contentType = { _, _ -> "playlist_track_row" }
                                    ) { index, track ->
                                        PlaylistTrackReorderRow(
                                            track = track,
                                            index = index,
                                            totalCount = selectedPlaylist.tracks.size,
                                            isActive = track.id == currentTrackId,
                                            onPlay = { onPlayPlaylist(selectedPlaylist, index, false) },
                                            onMoveUp = {
                                                onMoveTrackInPlaylist(selectedPlaylist.id, index, index - 1)
                                            },
                                            onMoveDown = {
                                                onMoveTrackInPlaylist(selectedPlaylist.id, index, index + 1)
                                            },
                                            onRemove = {
                                                onRemoveTrackFromPlaylist(selectedPlaylist.id, track.id)
                                            }
                                        )
                                        HorizontalDivider(thickness = 1.dp, color = colors.outlineVariant)
                                    }
                                }
                            } else {
                                item(key = "playlist_create_row", contentType = "playlist_create") {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(bottom = 12.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "${playlists.size} ${if (playlists.size == 1) "playlist" else "playlists"}",
                                            style = MaterialTheme.typography.labelLarge,
                                            color = colors.onSurfaceVariant
                                        )
                                        Row(
                                            modifier = Modifier
                                                .heightIn(min = 48.dp)
                                                .clip(CircleShape)
                                                .background(colors.accent)
                                                .clickable { showCreatePlaylistDialog = true }
                                                .padding(horizontal = 16.dp)
                                                .testTag("playlist_create_button"),
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.Add,
                                                contentDescription = null,
                                                tint = colors.onAccent,
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Text(
                                                text = "New playlist",
                                                style = MaterialTheme.typography.labelLarge,
                                                color = colors.onAccent,
                                                maxLines = 1
                                            )
                                        }
                                    }
                                }

                                items(
                                    items = playlists,
                                    key = { it.id },
                                    contentType = { "playlist_card" }
                                ) { playlist ->
                                    PlaylistCard(
                                        playlist = playlist,
                                        onOpen = { selectedPlaylistId = playlist.id },
                                        onPlay = { onPlayPlaylist(playlist, 0, false) },
                                        onShuffle = { onPlayPlaylist(playlist, 0, true) },
                                        onRename = { renameTargetPlaylist = playlist },
                                        onDelete = { deleteTargetPlaylist = playlist }
                                    )
                                    Spacer(Modifier.height(10.dp))
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showSortSheet) {
        LibrarySortBottomSheet(
            sortConfig = sortConfig,
            onSelectOption = onSelectSortOption,
            onSelectDirection = onSelectSortDirection,
            onDismiss = { showSortSheet = false }
        )
    }

    if (showCreatePlaylistDialog) {
        PlaylistNameDialog(
            title = "New playlist",
            confirmLabel = "Create",
            onConfirm = { name -> onCreatePlaylist(name, null) },
            onDismiss = { showCreatePlaylistDialog = false }
        )
    }

    renameTargetPlaylist?.let { target ->
        PlaylistNameDialog(
            title = "Rename playlist",
            confirmLabel = "Save",
            initialName = target.name,
            onConfirm = { newName -> onRenamePlaylist(target.id, newName) },
            onDismiss = { renameTargetPlaylist = null }
        )
    }

    deleteTargetPlaylist?.let { target ->
        AlertDialog(
            onDismissRequest = { deleteTargetPlaylist = null },
            containerColor = colors.surfaceContainerLow,
            title = {
                Text(
                    text = "Delete \"${target.name}\"?",
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    color = colors.onSurface
                )
            },
            text = {
                Text(
                    text = "This removes the playlist from your device. Your local audio files won't be deleted.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.onSurfaceVariant
                )
            },
            dismissButton = {
                TextButton(onClick = { deleteTargetPlaylist = null }) {
                    Text("Cancel", color = colors.onSurfaceVariant)
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (selectedPlaylistId == target.id) {
                            selectedPlaylistId = null
                        }
                        onDeletePlaylist(target.id)
                        deleteTargetPlaylist = null
                    },
                    modifier = Modifier.testTag("playlist_delete_confirm_button")
                ) {
                    Text("Delete", color = colors.accent)
                }
            }
        )
    }

    pickerTrack?.let { selected ->
        PlaylistPickerBottomSheet(
            track = selected,
            playlists = playlists,
            onAddToPlaylist = onAddTrackToPlaylist,
            onCreatePlaylist = onCreatePlaylist,
            onDismiss = { pickerTrack = null }
        )
    }

    addSongsPlaylist?.let { target ->
        AddSongsToPlaylistSheet(
            playlist = target,
            localTracks = tracks,
            onlineTracks = savedOnlineTracks,
            onAddTrack = onAddTrackToPlaylist,
            onDismiss = { addSongsPlaylistId = null }
        )
    }
}

@Composable
private fun LibraryTabStrip(
    selectedTab: LibraryTab,
    onTabSelected: (LibraryTab) -> Unit
) {
    val colors = ShurDesign.colors
    val spec = ShurDesign.spec
    val tabs = remember {
        listOf(
            LibraryTab.SONGS to R.string.library_tab_songs,
            LibraryTab.ALBUMS to R.string.library_tab_albums,
            LibraryTab.FOLDERS to R.string.library_tab_folders,
            LibraryTab.PLAYLISTS to R.string.library_tab_playlists
        )
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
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
                    color = contentColor,
                    maxLines = 1
                )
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
    onClick: () -> Unit,
    onAddToPlaylist: () -> Unit
) {
    val colors = ShurDesign.colors
    val spec = ShurDesign.spec
    val type = ShurDesign.type

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 68.dp)
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp)
            .testTag("track_row_${track.id}"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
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
                val trackSubtitle = track.subtitle(isRetro = spec.flags.isRetro)
                Text(
                    text = track.title,
                    style = MaterialTheme.typography.titleMedium.forText(track.title),
                    color = if (isActive) colors.accentText else colors.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = trackSubtitle,
                    style = MaterialTheme.typography.bodyMedium.forText(trackSubtitle),
                    color = colors.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        Text(
            text = TimeFormatter.formatDuration(track.durationSeconds),
            style = type.monoMedium,
            color = if (isActive) colors.accentText else colors.onSurfaceVariant
        )
        IconButton(
            onClick = onAddToPlaylist,
            modifier = Modifier.testTag("track_add_to_playlist_${track.id}")
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.PlaylistAdd,
                contentDescription = "Add to playlist",
                tint = colors.onSurfaceVariant,
                modifier = Modifier.size(20.dp)
            )
        }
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
