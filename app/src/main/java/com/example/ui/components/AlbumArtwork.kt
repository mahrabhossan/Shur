package com.example.ui.components

import android.net.Uri
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Album
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.ui.theme.ShurDesign

@Composable
fun AlbumArtworkImage(
    albumArtUri: String?,
    contentDescription: String,
    modifier: Modifier = Modifier,
    isHero: Boolean = false
) {
    var loadFailed by remember(albumArtUri) { mutableStateOf(false) }

    if (!albumArtUri.isNullOrBlank() && !loadFailed) {
        AsyncImage(
            model = Uri.parse(albumArtUri),
            contentDescription = contentDescription,
            contentScale = ContentScale.Crop,
            onError = { loadFailed = true },
            modifier = modifier
        )
    } else {
        LocalAudioPlaceholderArtwork(
            isHero = isHero,
            modifier = modifier
        )
    }
}

/**
 * Clean theme-matched placeholder artwork for local audio files without embedded album art.
 */
@Composable
private fun LocalAudioPlaceholderArtwork(
    isHero: Boolean,
    modifier: Modifier = Modifier
) {
    val colors = ShurDesign.colors
    Box(
        modifier = modifier.background(
            brush = Brush.linearGradient(
                colors = listOf(
                    colors.surfaceContainerHigh,
                    colors.primaryContainer
                )
            )
        ),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val center = Offset(size.width / 2f, size.height / 2f)
            val maxR = size.minDimension * 0.42f
            drawCircle(
                color = colors.outlineVariant.copy(alpha = 0.5f),
                radius = maxR,
                center = center,
                style = Stroke(width = if (isHero) 2f else 1.5f)
            )
            drawCircle(
                color = colors.outlineVariant.copy(alpha = 0.35f),
                radius = maxR * 0.65f,
                center = center,
                style = Stroke(width = if (isHero) 1.5f else 1f)
            )
        }
        Icon(
            imageVector = if (isHero) Icons.Filled.Album else Icons.Filled.MusicNote,
            contentDescription = null,
            tint = colors.accent.copy(alpha = 0.85f),
            modifier = Modifier.size(if (isHero) 68.dp else 24.dp)
        )
    }
}

@Composable
fun HeroAlbumArtwork(
    albumArtUri: String?,
    contentDescription: String,
    isVinylMode: Boolean,
    isPlaying: Boolean,
    modifier: Modifier = Modifier
) {
    val colors = ShurDesign.colors
    val shapes = ShurDesign.spec.shapes

    if (!isVinylMode) {
        Box(
            modifier = modifier
                .aspectRatio(1f)
                .clip(RoundedCornerShape(shapes.largeRadiusDp.dp))
                .background(colors.surfaceContainer)
                .border(1.dp, colors.outlineVariant, RoundedCornerShape(shapes.largeRadiusDp.dp))
        ) {
            AlbumArtworkImage(
                albumArtUri = albumArtUri,
                contentDescription = contentDescription,
                isHero = true,
                modifier = Modifier.fillMaxSize()
            )
        }
    } else {
        val infiniteTransition = rememberInfiniteTransition(label = "vinyl_spin")
        val angle by infiniteTransition.animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 16000, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "vinyl_angle"
        )
        val rotation = if (isPlaying) angle else 0f

        Box(
            modifier = modifier
                .aspectRatio(1f)
                .clip(RoundedCornerShape(shapes.largeRadiusDp.dp))
                .background(colors.surfaceContainer)
                .border(1.dp, colors.outlineVariant, RoundedCornerShape(shapes.largeRadiusDp.dp))
                .padding(14.dp),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(CircleShape)
                    .background(colors.onSurface)
                    .border(2.dp, colors.outlineVariant, CircleShape)
                    .padding(16.dp),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val center = Offset(size.width / 2f, size.height / 2f)
                    val maxR = size.minDimension / 2f
                    for (factor in listOf(0.96f, 0.88f, 0.80f)) {
                        drawCircle(
                            color = colors.surface.copy(alpha = 0.14f),
                            radius = maxR * factor,
                            center = center,
                            style = Stroke(width = 1.5f)
                        )
                    }
                }
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .border(1.dp, colors.outline, CircleShape)
                        .padding(10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer { rotationZ = rotation }
                            .clip(CircleShape)
                            .border(2.dp, colors.accent, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        AlbumArtworkImage(
                            albumArtUri = albumArtUri,
                            contentDescription = contentDescription,
                            isHero = true,
                            modifier = Modifier.fillMaxSize()
                        )
                        Box(
                            modifier = Modifier
                                .size(22.dp)
                                .clip(CircleShape)
                                .background(colors.surface)
                                .border(2.dp, colors.onSurface, CircleShape)
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun ThumbnailArtwork(
    albumArtUri: String?,
    contentDescription: String,
    size: Dp = 48.dp,
    asVinylLabel: Boolean = false,
    modifier: Modifier = Modifier
) {
    val colors = ShurDesign.colors
    val shapes = ShurDesign.spec.shapes

    if (asVinylLabel) {
        Box(
            modifier = modifier
                .size(size)
                .clip(CircleShape)
                .border(1.dp, colors.onSurface.copy(alpha = 0.55f), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            AlbumArtworkImage(
                albumArtUri = albumArtUri,
                contentDescription = contentDescription,
                isHero = false,
                modifier = Modifier.fillMaxSize()
            )
            Box(
                modifier = Modifier
                    .size(10.dp)
                    .clip(CircleShape)
                    .background(colors.surface)
                    .border(1.dp, colors.onSurface, CircleShape)
            )
        }
    } else {
        Box(
            modifier = modifier
                .size(size)
                .clip(RoundedCornerShape(shapes.smallRadiusDp.dp))
                .border(
                    width = if (ShurDesign.spec.flags.outlinedControls) 1.dp else 0.dp,
                    color = if (ShurDesign.spec.flags.outlinedControls) colors.outlineVariant else Color.Transparent,
                    shape = RoundedCornerShape(shapes.smallRadiusDp.dp)
                )
        ) {
            AlbumArtworkImage(
                albumArtUri = albumArtUri,
                contentDescription = contentDescription,
                isHero = false,
                modifier = Modifier.fillMaxSize()
            )
        }
    }
}
