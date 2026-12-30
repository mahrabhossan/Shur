package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.PlaylistAdd
import androidx.compose.material.icons.automirrored.filled.PlaylistAddCheck
import androidx.compose.material.icons.automirrored.filled.QueueMusic
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.NorthWest
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.model.Track
import com.example.core.state.TimeFormatter
import com.example.core.state.UserPlaylist
import com.example.ui.components.PlaylistPickerBottomSheet
import com.example.ui.components.ThumbnailArtwork
import com.example.ui.components.rememberThrottledAction
import com.example.ui.theme.ShurDesign
import com.example.ui.theme.asShurHeadline
import com.example.ui.theme.forText

data class OnlineUiState(
    val query: String = "",
    val wifiOnly: Boolean = false,
    val autoplayEnabled: Boolean = true,
    val isSearching: Boolean = false,
    val isLoadingSuggestions: Boolean = false,
    val suggestions: List<String> = emptyList(),
    val hasSearched: Boolean = false,
    val loadingTrackId: String? = null,
    val results: List<Track> = emptyList(),
    val queue: List<Track> = emptyList(),
    val errorMessage: String? = null
)

@Composable
fun OnlineScreen(
    state: OnlineUiState,
    currentTrackId: String?,
    onQueryChange: (String) -> Unit,
    onSearch: () -> Unit,
    onToggleWifiOnly: (Boolean) -> Unit,
    onToggleAutoplay: (Boolean) -> Unit,
    onPlayTrack: (Track) -> Unit,
    onToggleQueue: (Track) -> Unit,
    onPlayQueue: () -> Unit,
    onClearQueue: () -> Unit,
    onDismissError: () -> Unit,
    modifier: Modifier = Modifier,
    onSelectSuggestion: (String) -> Unit = { suggestion ->
        onQueryChange(suggestion)
        onSearch()
    },
    playlists: List<UserPlaylist> = emptyList(),
    favoriteTrackIds: Set<String> = emptySet(),
    onToggleFavorite: (Track) -> Unit = {},
    onAddToPlaylist: (String, Track) -> Unit = { _, _ -> },
    onCreatePlaylist: (String, ((String) -> Unit)?) -> Unit = { _, _ -> }
) {
    val colors = ShurDesign.colors
    val spec = ShurDesign.spec
    val type = ShurDesign.type
    val keyboard = LocalSoftwareKeyboardController.current
    val cardShape = RoundedCornerShape(spec.shapes.mediumRadiusDp.dp)
    val queuedIds = remember(state.queue) { state.queue.map { it.id }.toSet() }
    val isLoadingQueued = state.loadingTrackId != null && state.loadingTrackId in queuedIds
    var playlistPickerTrack by remember { mutableStateOf<Track?>(null) }

    val safeSearch = rememberThrottledAction(cooldownMs = 350L, onAction = onSearch)
    val safeSelectSuggestion = rememberThrottledAction<String>(cooldownMs = 250L, onAction = onSelectSuggestion)
    val safePlayTrack = rememberThrottledAction<Track>(cooldownMs = 350L, onAction = onPlayTrack)
    val safePlayQueue = rememberThrottledAction(cooldownMs = 400L, onAction = onPlayQueue)
    val safeClearQueue = rememberThrottledAction(cooldownMs = 350L, onAction = onClearQueue)
    val safeToggleQueue = rememberThrottledAction<Track>(cooldownMs = 250L, onAction = onToggleQueue)
    val safeToggleFavorite = rememberThrottledAction<Track>(cooldownMs = 250L, onAction = onToggleFavorite)

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Screen Header
        item(key = "online_header", contentType = "header") {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = stringResource(R.string.online_title).asShurHeadline(spec),
                    style = MaterialTheme.typography.headlineLarge,
                    color = colors.onSurface
                )
                Text(
                    text = stringResource(R.string.online_subtitle),
                    style = if (spec.flags.monoSubtitles) type.monoMedium else MaterialTheme.typography.bodyMedium,
                    color = colors.onSurfaceVariant
                )
            }
            Spacer(Modifier.height(4.dp))
        }

        // Wi-Fi Only Switch Card
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(cardShape)
                    .background(if (spec.flags.isDot) colors.surfaceContainerLow else colors.surfaceContainer)
                    .then(
                        if (spec.flags.outlinedControls) {
                            Modifier.border(1.dp, colors.outlineVariant, cardShape)
                        } else {
                            Modifier
                        }
                    )
                    .clickable { onToggleWifiOnly(!state.wifiOnly) }
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(if (state.wifiOnly) colors.accentContainer else colors.surfaceContainerHigh),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.Wifi,
                        contentDescription = null,
                        tint = if (state.wifiOnly) colors.accent else colors.onSurfaceVariant,
                        modifier = Modifier.size(20.dp)
                    )
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = stringResource(R.string.online_wifi_only_title),
                        style = MaterialTheme.typography.titleMedium,
                        color = colors.onSurface
                    )
                    Text(
                        text = stringResource(R.string.online_wifi_only_subtitle),
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.onSurfaceVariant
                    )
                }

                Switch(
                    checked = state.wifiOnly,
                    onCheckedChange = onToggleWifiOnly,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = colors.onAccent,
                        checkedTrackColor = colors.accent
                    ),
                    modifier = Modifier.testTag("online_wifi_only_switch")
                )
            }
        }

        // Autoplay Switch Card (on by default)
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(cardShape)
                    .background(colors.surfaceContainer)
                    .then(
                        if (spec.flags.outlinedControls) {
                            Modifier.border(1.dp, colors.outlineVariant, cardShape)
                        } else {
                            Modifier
                        }
                    )
                    .clickable { onToggleAutoplay(!state.autoplayEnabled) }
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(if (state.autoplayEnabled) colors.accentContainer else colors.surfaceContainerHigh),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.QueueMusic,
                        contentDescription = null,
                        tint = if (state.autoplayEnabled) colors.accent else colors.onSurfaceVariant,
                        modifier = Modifier.size(20.dp)
                    )
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = stringResource(R.string.online_autoplay_title),
                        style = MaterialTheme.typography.titleMedium,
                        color = colors.onSurface
                    )
                    Text(
                        text = stringResource(R.string.online_autoplay_subtitle),
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.onSurfaceVariant
                    )
                }

                Switch(
                    checked = state.autoplayEnabled,
                    onCheckedChange = onToggleAutoplay,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = colors.onAccent,
                        checkedTrackColor = colors.accent
                    ),
                    modifier = Modifier.testTag("online_autoplay_switch")
                )
            }
        }

        // Search Input + Action Button
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = state.query,
                    onValueChange = onQueryChange,
                    placeholder = {
                        Text(
                            text = stringResource(R.string.online_search_hint),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Filled.Search,
                            contentDescription = null,
                            tint = colors.onSurfaceVariant
                        )
                    },
                    trailingIcon = {
                        if (state.query.isNotEmpty()) {
                            IconButton(
                                onClick = { onQueryChange("") },
                                modifier = Modifier.testTag("online_clear_search_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Close,
                                    contentDescription = stringResource(R.string.online_clear_search_desc),
                                    tint = colors.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    },
                    singleLine = true,
                    shape = cardShape,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(
                        onSearch = {
                            keyboard?.hide()
                            safeSearch()
                        }
                    ),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = colors.accent,
                        unfocusedBorderColor = colors.outlineVariant,
                        focusedContainerColor = colors.surfaceContainerLow,
                        unfocusedContainerColor = colors.surfaceContainerLow,
                        focusedTextColor = colors.onSurface,
                        unfocusedTextColor = colors.onSurface,
                        cursorColor = colors.accent
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("online_search_input")
                )

                Box(
                    modifier = Modifier
                        .heightIn(min = 52.dp)
                        .clip(cardShape)
                        .background(colors.accent)
                        .clickable(enabled = !state.isSearching) {
                            keyboard?.hide()
                            safeSearch()
                        }
                        .padding(horizontal = 16.dp)
                        .testTag("online_search_button"),
                    contentAlignment = Alignment.Center
                ) {
                    if (state.isSearching) {
                        CircularProgressIndicator(
                            color = colors.onAccent,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(20.dp)
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Filled.Search,
                            contentDescription = stringResource(R.string.online_search_desc),
                            tint = colors.onAccent,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
            }
        }

        // YouTube Autocomplete Suggestions (debounced 300ms after 2 characters)
        item(key = "online_suggestions_card", contentType = "suggestions") {
            val showSuggestions = state.suggestions.isNotEmpty() || state.isLoadingSuggestions
            AnimatedVisibility(
                visible = showSuggestions,
                enter = fadeIn(tween(140)) + expandVertically(tween(140)),
                exit = fadeOut(tween(120)) + shrinkVertically(tween(120))
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(cardShape)
                        .background(colors.surfaceContainerLow)
                        .border(1.dp, colors.outlineVariant, cardShape)
                        .testTag("online_suggestions_list")
                ) {
                    if (state.isLoadingSuggestions) {
                        LinearProgressIndicator(
                            modifier = Modifier.fillMaxWidth(),
                            color = colors.accent,
                            trackColor = colors.surfaceContainerHigh
                        )
                    }
                    state.suggestions.forEachIndexed { index, suggestion ->
                        key(suggestion) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .clickable {
                                        keyboard?.hide()
                                        safeSelectSuggestion(suggestion)
                                    }
                                    .padding(horizontal = 14.dp, vertical = 10.dp)
                                    .testTag("online_suggestion_item_$index"),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Search,
                                    contentDescription = null,
                                    tint = colors.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = suggestion,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = colors.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Icon(
                                    imageVector = Icons.Filled.NorthWest,
                                    contentDescription = null,
                                    tint = colors.onSurfaceVariant,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                            if (index < state.suggestions.lastIndex) {
                                HorizontalDivider(
                                    thickness = 1.dp,
                                    color = colors.outlineVariant,
                                    modifier = Modifier.padding(horizontal = 14.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        // Subtle searching progress bar when updating non-empty results
        item(key = "online_searching_bar", contentType = "loading_indicator") {
            AnimatedVisibility(
                visible = state.isSearching && state.results.isNotEmpty(),
                enter = fadeIn(tween(150)) + expandVertically(tween(150)),
                exit = fadeOut(tween(150)) + shrinkVertically(tween(150))
            ) {
                LinearProgressIndicator(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(CircleShape),
                    color = colors.accent,
                    trackColor = colors.surfaceContainerHigh
                )
            }
        }

        // Error Banner
        item(key = "online_error_banner", contentType = "error_banner") {
            AnimatedVisibility(
                visible = state.errorMessage != null,
                enter = fadeIn(tween(160)) + expandVertically(tween(160)),
                exit = fadeOut(tween(140)) + shrinkVertically(tween(140))
            ) {
                val errorText = state.errorMessage.orEmpty()
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(cardShape)
                        .background(colors.errorContainer)
                        .padding(horizontal = 14.dp, vertical = 12.dp)
                        .testTag("online_error_card"),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Filled.ErrorOutline,
                        contentDescription = null,
                        tint = colors.onErrorContainer,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = errorText,
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.onErrorContainer,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = onDismissError) {
                        Icon(
                            imageVector = Icons.Outlined.Close,
                            contentDescription = stringResource(R.string.online_dismiss_error_desc),
                            tint = colors.onErrorContainer,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }

        // Online Queue Section
        if (state.queue.isNotEmpty()) {
            item(key = "online_queue_card", contentType = "queue_card") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(cardShape)
                        .background(colors.surfaceContainerLow)
                        .border(1.dp, colors.outlineVariant, cardShape)
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.online_queue_title),
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = colors.onSurface
                            )
                            Text(
                                text = stringResource(R.string.online_queue_count, state.queue.size),
                                style = type.monoMedium,
                                color = colors.onSurfaceVariant
                            )
                        }

                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .clip(CircleShape)
                                    .background(colors.surfaceContainer)
                                    .clickable(onClick = safeClearQueue)
                                    .padding(horizontal = 12.dp)
                                    .testTag("online_clear_queue_button"),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = stringResource(R.string.online_clear_queue),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = colors.onSurfaceVariant,
                                    maxLines = 1
                                )
                            }

                            Row(
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .clip(CircleShape)
                                    .background(colors.accent)
                                    .clickable(enabled = !isLoadingQueued, onClick = safePlayQueue)
                                    .padding(horizontal = 14.dp)
                                    .testTag("online_play_queue_button"),
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                if (isLoadingQueued) {
                                    CircularProgressIndicator(
                                        color = colors.onAccent,
                                        strokeWidth = 2.dp,
                                        modifier = Modifier.size(16.dp)
                                    )
                                } else {
                                    Icon(
                                        imageVector = Icons.Filled.PlayArrow,
                                        contentDescription = null,
                                        tint = colors.onAccent,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                Text(
                                    text = stringResource(R.string.online_play_queue),
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                    color = colors.onAccent,
                                    maxLines = 1
                                )
                            }
                        }
                    }

                    state.queue.forEach { queuedTrack ->
                        key(queuedTrack.id) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { safePlayTrack(queuedTrack) }
                                    .padding(vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text(
                                    text = queuedTrack.title,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = if (queuedTrack.id == currentTrackId) colors.accentText else colors.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    text = TimeFormatter.formatDuration(queuedTrack.durationSeconds, spec.flags.zeroPaddedTime),
                                    style = type.monoMedium,
                                    color = colors.onSurfaceVariant,
                                    maxLines = 1
                                )
                                IconButton(onClick = { safeToggleQueue(queuedTrack) }) {
                                    Icon(
                                        imageVector = Icons.Outlined.Close,
                                        contentDescription = stringResource(R.string.queue_sheet_remove),
                                        tint = colors.onSurfaceVariant,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Loading / Empty / Results
        if (state.isSearching && state.results.isEmpty()) {
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 40.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    CircularProgressIndicator(color = colors.accent)
                    Text(
                        text = stringResource(R.string.online_searching),
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.onSurfaceVariant
                    )
                }
            }
        } else if (state.results.isEmpty()) {
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 36.dp, horizontal = 16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(64.dp)
                            .clip(CircleShape)
                            .background(colors.surfaceContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Public,
                            contentDescription = null,
                            tint = colors.accent,
                            modifier = Modifier.size(30.dp)
                        )
                    }
                    Text(
                        text = stringResource(
                            if (state.hasSearched) R.string.online_no_results_title
                            else R.string.online_empty_title
                        ),
                        style = MaterialTheme.typography.titleLarge,
                        color = colors.onSurface,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        text = stringResource(
                            if (state.hasSearched) R.string.online_no_results_body
                            else R.string.online_empty_body
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                }
            }
        } else {
            item(key = "online_results_header", contentType = "results_header") {
                Text(
                    text = stringResource(R.string.online_results_header, state.results.size),
                    style = MaterialTheme.typography.labelLarge,
                    color = colors.onSurfaceVariant
                )
            }

            items(
                items = state.results,
                key = { it.id },
                contentType = { "online_result" }
            ) { track ->
                val isActive = track.id == currentTrackId
                val isQueued = track.id in queuedIds
                val isLoadingThis = state.loadingTrackId == track.id

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(if (spec.flags.isDot) 16.dp else 12.dp))
                        .background(
                            if (isActive) colors.accentContainer.copy(alpha = 0.55f)
                            else if (spec.flags.isDot) colors.surfaceContainerLow
                            else androidx.compose.ui.graphics.Color.Transparent
                        )
                        .then(
                            if (spec.flags.isDot) {
                                Modifier.border(
                                    1.dp,
                                    if (isActive) colors.accent else colors.outlineVariant,
                                    RoundedCornerShape(16.dp)
                                )
                            } else {
                                Modifier
                            }
                        )
                        .clickable(enabled = !isLoadingThis) { safePlayTrack(track) }
                        .padding(vertical = 10.dp, horizontal = 10.dp)
                        .testTag("online_result_${track.id}"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    ThumbnailArtwork(
                        albumArtUri = track.albumArtUri,
                        contentDescription = track.title,
                        size = 52.dp,
                        asVinylLabel = false
                    )

                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = track.title,
                            style = MaterialTheme.typography.titleMedium.forText(track.title),
                            color = if (isActive) colors.accentText else colors.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${track.artist} · ${
                                TimeFormatter.formatDuration(
                                    track.durationSeconds,
                                    zeroPadMinutes = spec.flags.zeroPaddedTime
                                )
                            }",
                            style = if (spec.flags.monoSubtitles) type.monoMedium else MaterialTheme.typography.bodyMedium,
                            color = colors.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    if (isLoadingThis) {
                        Box(
                            modifier = Modifier.size(48.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator(
                                color = colors.accent,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    } else {
                        val isFav = track.id in favoriteTrackIds
                        var menuExpanded by remember { mutableStateOf(false) }

                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(
                                onClick = { safeToggleQueue(track) },
                                modifier = Modifier.testTag("online_queue_toggle_${track.id}")
                            ) {
                                Icon(
                                    imageVector = if (isQueued) {
                                        Icons.AutoMirrored.Filled.PlaylistAddCheck
                                    } else {
                                        Icons.AutoMirrored.Filled.PlaylistAdd
                                    },
                                    contentDescription = stringResource(
                                        if (isQueued) R.string.online_remove_from_queue_desc
                                        else R.string.online_add_to_queue_desc
                                    ),
                                    tint = if (isQueued) colors.accent else colors.onSurfaceVariant,
                                    modifier = Modifier.size(22.dp)
                                )
                            }

                            Box {
                                IconButton(
                                    onClick = { menuExpanded = true },
                                    modifier = Modifier.testTag("online_more_actions_${track.id}")
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.MoreVert,
                                        contentDescription = stringResource(R.string.online_more_actions_desc),
                                        tint = if (isFav) colors.accent else colors.onSurfaceVariant,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }

                                DropdownMenu(
                                    expanded = menuExpanded,
                                    onDismissRequest = { menuExpanded = false },
                                    containerColor = colors.surfaceContainerLow
                                ) {
                                    DropdownMenuItem(
                                        text = {
                                            Text(
                                                text = if (isFav) "Remove from Favorites" else "Add to Favorites",
                                                color = colors.onSurface
                                            )
                                        },
                                        leadingIcon = {
                                            Icon(
                                                imageVector = if (isFav) Icons.Filled.Bookmark else Icons.Outlined.BookmarkBorder,
                                                contentDescription = null,
                                                tint = if (isFav) colors.accent else colors.onSurfaceVariant
                                            )
                                        },
                                        onClick = {
                                            menuExpanded = false
                                            safeToggleFavorite(track)
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = {
                                            Text(
                                                text = "Add to playlist",
                                                color = colors.onSurface
                                            )
                                        },
                                        leadingIcon = {
                                            Icon(
                                                imageVector = Icons.AutoMirrored.Filled.PlaylistAdd,
                                                contentDescription = null,
                                                tint = colors.onSurfaceVariant
                                            )
                                        },
                                        onClick = {
                                            menuExpanded = false
                                            playlistPickerTrack = track
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
                HorizontalDivider(thickness = 1.dp, color = colors.outlineVariant)
            }
        }
    }

    playlistPickerTrack?.let { selected ->
        PlaylistPickerBottomSheet(
            track = selected,
            playlists = playlists,
            onAddToPlaylist = onAddToPlaylist,
            onCreatePlaylist = onCreatePlaylist,
            onDismiss = { playlistPickerTrack = null }
        )
    }
}
