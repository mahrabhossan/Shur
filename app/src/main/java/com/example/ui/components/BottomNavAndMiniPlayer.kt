package com.example.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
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
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.outlined.LibraryMusic
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.model.Track
import com.example.ui.theme.ShurDesign
import com.example.ui.theme.forText

enum class ShurDestination(
    val route: String,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
) {
    LIBRARY(
        route = "library",
        labelRes = R.string.nav_library,
        selectedIcon = Icons.Filled.LibraryMusic,
        unselectedIcon = Icons.Outlined.LibraryMusic,
        testTag = "nav_library"
    ),
    ONLINE(
        route = "online",
        labelRes = R.string.nav_online,
        selectedIcon = Icons.Filled.Public,
        unselectedIcon = Icons.Outlined.Public,
        testTag = "nav_online"
    ),
    FOCUS(
        route = "focus",
        labelRes = R.string.nav_focus,
        selectedIcon = Icons.Filled.Timer,
        unselectedIcon = Icons.Outlined.Timer,
        testTag = "nav_focus"
    ),
    IDENTIFY(
        route = "identify",
        labelRes = R.string.nav_identify,
        selectedIcon = Icons.Filled.Mic,
        unselectedIcon = Icons.Outlined.Mic,
        testTag = "nav_identify"
    ),
    THEMES(
        route = "themes",
        labelRes = R.string.nav_themes,
        selectedIcon = Icons.Filled.Palette,
        unselectedIcon = Icons.Outlined.Palette,
        testTag = "nav_themes"
    )
}

const val ROUTE_NOW_PLAYING = "now_playing"
const val ROUTE_LYRICS = "lyrics"
const val ROUTE_RECOGNITION_TEST = "recognition_test"
const val ROUTE_MY_STATS = "my_stats"

@Composable
fun ShurMiniPlayer(
    track: Track,
    isPlaying: Boolean,
    isBuffering: Boolean = false,
    onOpenNowPlaying: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onNext: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = ShurDesign.colors
    val spec = ShurDesign.spec
    val type = ShurDesign.type
    val shape = RoundedCornerShape(spec.shapes.mediumRadiusDp.dp)
    val safeOpenNowPlaying = rememberThrottledAction(cooldownMs = 350L, onAction = onOpenNowPlaying)
    val safeNext = rememberThrottledAction(cooldownMs = 280L, onAction = onNext)

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 8.dp)
            .clip(shape)
            .border(1.dp, colors.outlineVariant, shape)
            .clickable(onClick = safeOpenNowPlaying)
            .testTag("mini_player_card"),
        shape = shape,
        color = if (spec.flags.isDot) colors.surfaceContainerLow else colors.surfaceContainer
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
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
                    asVinylLabel = spec.flags.vinylArtwork
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = track.title,
                        style = MaterialTheme.typography.titleMedium.forText(track.title),
                        color = colors.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = track.artist,
                        style = (if (spec.flags.monoSubtitles) type.monoMedium else MaterialTheme.typography.bodyMedium)
                            .forText(track.artist),
                        color = colors.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Spacer(Modifier.width(8.dp))

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(colors.accent)
                        .clickable(onClick = onTogglePlayPause)
                        .testTag("mini_player_play_button"),
                    contentAlignment = Alignment.Center
                ) {
                    if (isBuffering) {
                        CircularProgressIndicator(
                            color = colors.onAccent,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(20.dp)
                        )
                    } else {
                        AnimatedContent(
                            targetState = isPlaying,
                            transitionSpec = {
                                fadeIn(animationSpec = tween(140)) togetherWith fadeOut(animationSpec = tween(110))
                            },
                            label = "mini_play_icon"
                        ) { playing ->
                            Icon(
                                imageVector = if (playing) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                                contentDescription = stringResource(
                                    if (playing) R.string.now_playing_pause_desc else R.string.now_playing_play_desc
                                ),
                                tint = colors.onAccent,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                    }
                }

                IconButton(
                    onClick = safeNext,
                    modifier = Modifier.testTag("mini_player_next_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.SkipNext,
                        contentDescription = stringResource(R.string.now_playing_next_desc),
                        tint = colors.onSurface,
                        modifier = Modifier.size(24.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun ShurBottomNav(
    currentRoute: String,
    onNavigate: (ShurDestination) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = ShurDesign.colors
    val spec = ShurDesign.spec
    val safeNavigate = rememberThrottledAction<ShurDestination>(cooldownMs = 260L, onAction = onNavigate)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(colors.surfaceContainerLow)
    ) {
        HorizontalDivider(thickness = 1.dp, color = colors.outlineVariant)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.navigationBars)
                .padding(horizontal = 8.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            ShurDestination.entries.forEach { dest ->
                val selected = currentRoute == dest.route
                val iconTint by animateColorAsState(
                    targetValue = if (selected) colors.accent else colors.onSurfaceVariant,
                    animationSpec = tween(160),
                    label = "nav_icon_tint"
                )
                val labelColor by animateColorAsState(
                    targetValue = if (selected) {
                        if (spec.flags.activeNavUsesOnSurfaceLabel) colors.onSurface else colors.accentText
                    } else {
                        colors.onSurfaceVariant
                    },
                    animationSpec = tween(160),
                    label = "nav_label_color"
                )

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 64.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { safeNavigate(dest) }
                        .padding(vertical = 8.dp)
                        .testTag(dest.testTag),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterVertically)
                ) {
                    Icon(
                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                        contentDescription = stringResource(dest.labelRes),
                        tint = iconTint,
                        modifier = Modifier.size(24.dp)
                    )
                    Text(
                        text = stringResource(dest.labelRes),
                        style = MaterialTheme.typography.labelMedium,
                        color = labelColor,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@Composable
fun ShurNavigationRail(
    currentRoute: String,
    onNavigate: (ShurDestination) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = ShurDesign.colors
    val spec = ShurDesign.spec

    NavigationRail(
        modifier = modifier,
        containerColor = colors.surfaceContainerLow
    ) {
        Spacer(Modifier.height(16.dp))
        ShurDestination.entries.forEach { dest ->
            val selected = currentRoute == dest.route
            NavigationRailItem(
                selected = selected,
                onClick = { onNavigate(dest) },
                icon = {
                    Icon(
                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                        contentDescription = stringResource(dest.labelRes)
                    )
                },
                label = {
                    Text(
                        text = stringResource(dest.labelRes),
                        style = MaterialTheme.typography.labelMedium
                    )
                },
                colors = NavigationRailItemDefaults.colors(
                    selectedIconColor = colors.accent,
                    selectedTextColor = if (spec.flags.activeNavUsesOnSurfaceLabel) colors.onSurface else colors.accentText,
                    indicatorColor = colors.accentContainer,
                    unselectedIconColor = colors.onSurfaceVariant,
                    unselectedTextColor = colors.onSurfaceVariant
                ),
                modifier = Modifier.testTag("${dest.testTag}_rail")
            )
        }
    }
}
