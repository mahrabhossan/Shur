package com.example.ui.theme

import android.app.Activity
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import com.example.core.model.ShurPresets
import com.example.core.model.ShurShapeSpec
import com.example.core.model.ShurThemeSpec

val LocalShurThemeSpec = staticCompositionLocalOf { ShurPresets.Minimal }
val LocalShurColors = staticCompositionLocalOf { ShurPresets.Minimal.palette.toComposeColors() }
val LocalShurTypeTokens = staticCompositionLocalOf { ShurPresets.Minimal.typography.toComposeTypeTokens() }

object ShurDesign {
    val spec: ShurThemeSpec
        @Composable
        @ReadOnlyComposable
        get() = LocalShurThemeSpec.current

    val colors: ShurColors
        @Composable
        @ReadOnlyComposable
        get() = LocalShurColors.current

    val type: ShurTypeTokens
        @Composable
        @ReadOnlyComposable
        get() = LocalShurTypeTokens.current
}

fun ShurThemeSpec.toMaterialColorScheme(c: ShurColors): ColorScheme {
    return if (flags.isDark) {
        darkColorScheme(
            primary = c.accent,
            onPrimary = c.onAccent,
            primaryContainer = c.accentContainer,
            onPrimaryContainer = c.onAccentContainer,
            secondary = c.secondary,
            onSecondary = c.onSecondary,
            secondaryContainer = c.secondaryContainer,
            onSecondaryContainer = c.onSecondaryContainer,
            tertiary = c.tertiary,
            onTertiary = c.onTertiary,
            tertiaryContainer = c.tertiaryContainer,
            onTertiaryContainer = c.onTertiaryContainer,
            error = c.error,
            onError = c.onError,
            errorContainer = c.errorContainer,
            onErrorContainer = c.onErrorContainer,
            background = c.background,
            onBackground = c.onBackground,
            surface = c.surface,
            onSurface = c.onSurface,
            surfaceVariant = c.surfaceVariant,
            onSurfaceVariant = c.onSurfaceVariant,
            surfaceContainerLowest = c.surfaceContainerLowest,
            surfaceContainerLow = c.surfaceContainerLow,
            surfaceContainer = c.surfaceContainer,
            surfaceContainerHigh = c.surfaceContainerHigh,
            surfaceContainerHighest = c.surfaceContainerHighest,
            outline = c.outline,
            outlineVariant = c.outlineVariant,
            inverseSurface = c.inverseSurface,
            inverseOnSurface = c.inverseOnSurface,
            inversePrimary = c.inversePrimary
        )
    } else {
        lightColorScheme(
            primary = c.accent,
            onPrimary = c.onAccent,
            primaryContainer = c.accentContainer,
            onPrimaryContainer = c.onAccentContainer,
            secondary = c.secondary,
            onSecondary = c.onSecondary,
            secondaryContainer = c.secondaryContainer,
            onSecondaryContainer = c.onSecondaryContainer,
            tertiary = c.tertiary,
            onTertiary = c.onTertiary,
            tertiaryContainer = c.tertiaryContainer,
            onTertiaryContainer = c.onTertiaryContainer,
            error = c.error,
            onError = c.onError,
            errorContainer = c.errorContainer,
            onErrorContainer = c.onErrorContainer,
            background = c.background,
            onBackground = c.onBackground,
            surface = c.surface,
            onSurface = c.onSurface,
            surfaceVariant = c.surfaceVariant,
            onSurfaceVariant = c.onSurfaceVariant,
            surfaceContainerLowest = c.surfaceContainerLowest,
            surfaceContainerLow = c.surfaceContainerLow,
            surfaceContainer = c.surfaceContainer,
            surfaceContainerHigh = c.surfaceContainerHigh,
            surfaceContainerHighest = c.surfaceContainerHighest,
            outline = c.outline,
            outlineVariant = c.outlineVariant,
            inverseSurface = c.inverseSurface,
            inverseOnSurface = c.inverseOnSurface,
            inversePrimary = c.inversePrimary
        )
    }
}

fun ShurShapeSpec.toComposeShapes(): Shapes = Shapes(
    extraSmall = RoundedCornerShape(smallRadiusDp.dp),
    small = RoundedCornerShape(smallRadiusDp.dp),
    medium = RoundedCornerShape(mediumRadiusDp.dp),
    large = RoundedCornerShape(largeRadiusDp.dp),
    extraLarge = RoundedCornerShape(extraLargeRadiusDp.dp)
)

@Composable
fun ShurTheme(
    spec: ShurThemeSpec = ShurPresets.Minimal,
    content: @Composable () -> Unit
) {
    val colors = remember(spec.palette) { spec.palette.toComposeColors() }
    val typeTokens = remember(spec.typography) { spec.typography.toComposeTypeTokens() }
    val colorScheme = remember(spec, colors) { spec.toMaterialColorScheme(colors) }
    val shapes = remember(spec.shapes) { spec.shapes.toComposeShapes() }

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            val insetsController = WindowCompat.getInsetsController(window, view)
            insetsController.isAppearanceLightStatusBars = !spec.flags.isDark
            insetsController.isAppearanceLightNavigationBars = !spec.flags.isDark
        }
    }

    CompositionLocalProvider(
        LocalShurThemeSpec provides spec,
        LocalShurColors provides colors,
        LocalShurTypeTokens provides typeTokens
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = typeTokens.typography,
            shapes = shapes,
            content = content
        )
    }
}

/**
 * Helper to apply theme-driven uppercase headline styling (used in Bold Poster theme).
 */
fun String.asShurHeadline(spec: ShurThemeSpec): String =
    if (spec.typography.uppercaseHeadlines) uppercase() else this

/**
 * Draws the active theme background — a flat surface for classic themes, or a crisp
 * repeating dot-matrix grid tiled efficiently via BitmapShader when [dotMatrixBackground] is enabled.
 */
@Composable
fun Modifier.shurScreenBackground(
    spec: ShurThemeSpec = ShurDesign.spec,
    colors: ShurColors = ShurDesign.colors
): Modifier {
    if (!spec.flags.dotMatrixBackground) {
        return this.background(colors.surface)
    }

    val density = androidx.compose.ui.platform.LocalDensity.current
    val spacingPx = remember(density) { with(density) { 12.dp.toPx() }.toInt().coerceAtLeast(8) }
    val dotRadiusPx = remember(density) { with(density) { 0.95.dp.toPx() }.coerceAtLeast(1f) }
    val dotArgb = remember(colors.onBackground, spec.flags.isDark) {
        val alpha = if (spec.flags.isDark) 0.14f else 0.11f
        colors.onBackground.copy(alpha = alpha).toArgb()
    }
    val tilePaint = remember(spacingPx, dotRadiusPx, dotArgb) {
        val bitmap = android.graphics.Bitmap.createBitmap(
            spacingPx,
            spacingPx,
            android.graphics.Bitmap.Config.ARGB_8888
        )
        val c = android.graphics.Canvas(bitmap)
        val p = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
            color = dotArgb
            style = android.graphics.Paint.Style.FILL
        }
        val half = spacingPx / 2f
        c.drawCircle(half, half, dotRadiusPx, p)
        android.graphics.Paint().apply {
            shader = android.graphics.BitmapShader(
                bitmap,
                android.graphics.Shader.TileMode.REPEAT,
                android.graphics.Shader.TileMode.REPEAT
            )
        }
    }

    return this
        .background(colors.background)
        .drawBehind {
            drawContext.canvas.nativeCanvas.drawRect(0f, 0f, size.width, size.height, tilePaint)
        }
}

