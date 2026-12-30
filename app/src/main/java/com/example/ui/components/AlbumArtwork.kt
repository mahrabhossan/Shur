package com.example.ui.components

import android.net.Uri
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.CachePolicy
import coil.request.ImageRequest
import com.example.ui.theme.ShurDesign

@Composable
fun AlbumArtworkImage(
    albumArtUri: String?,
    contentDescription: String,
    modifier: Modifier = Modifier,
    isHero: Boolean = false,
    targetSizePx: Int? = null
) {
    var loadFailed by remember(albumArtUri) { mutableStateOf(false) }

    if (!albumArtUri.isNullOrBlank() && !loadFailed) {
        val context = LocalContext.current
        val maxDecodePx = targetSizePx ?: if (isHero) 1024 else 256
        val imageRequest = remember(context, albumArtUri, maxDecodePx) {
            val cacheTier = if (maxDecodePx >= 720) "hero" else "thumb"
            val cacheKey = "${albumArtUri}_$cacheTier"
            ImageRequest.Builder(context)
                .data(Uri.parse(albumArtUri))
                .size(maxDecodePx)
                .memoryCacheKey(cacheKey)
                .diskCacheKey(cacheKey)
                .memoryCachePolicy(CachePolicy.ENABLED)
                .diskCachePolicy(CachePolicy.ENABLED)
                .allowHardware(true)
                .build()
        }
        AsyncImage(
            model = imageRequest,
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
    isPlaying: Boolean,
    modifier: Modifier = Modifier,
    fadeTargetColor: Color = ShurDesign.colors.surface
) {
    val artScale by animateFloatAsState(
        targetValue = if (isPlaying) 1.03f else 1.0f,
        animationSpec = spring(
            dampingRatio = 0.85f,
            stiffness = 180f
        ),
        label = "cover_art_scale"
    )

    Box(
        modifier = modifier
            .clip(androidx.compose.ui.graphics.RectangleShape)
            .background(ShurDesign.colors.surfaceContainerHigh)
    ) {
        Crossfade(
            targetState = albumArtUri,
            animationSpec = tween(durationMillis = 200),
            label = "hero_cover_crossfade"
        ) { currentArtUri ->
            AlbumArtworkImage(
                albumArtUri = currentArtUri,
                contentDescription = contentDescription,
                isHero = true,
                targetSizePx = 1024,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        scaleX = artScale
                        scaleY = artScale
                    }
            )
        }

        // Subtle top scrim so floating overlay controls stay readable on any cover art.
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    brush = Brush.verticalGradient(
                        0.0f to Color.Black.copy(alpha = 0.34f),
                        0.28f to Color.Black.copy(alpha = 0.08f),
                        0.45f to Color.Transparent
                    )
                )
        )

        // Seamless bottom fade melting edge-to-edge art into the warm surface background.
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    brush = Brush.verticalGradient(
                        0.52f to Color.Transparent,
                        0.82f to fadeTargetColor.copy(alpha = 0.72f),
                        1.0f to fadeTargetColor
                    )
                )
        )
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
