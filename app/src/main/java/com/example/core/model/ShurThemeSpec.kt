package com.example.core.model

/**
 * Selectable theme modes persisted locally.
 * AUTO resolves to MINIMAL during daytime (06:00–18:59) and POSTER at night (19:00–05:59).
 */
enum class ShurThemeId(val storageKey: String) {
    MINIMAL("minimal"),
    RETRO("retro"),
    POSTER("poster"),
    DOT_LIGHT("dot_light"),
    DOT_DARK("dot_dark"),
    AUTO("auto"),
    CUSTOM("custom");

    companion object {
        fun fromStorageKey(key: String?): ShurThemeId =
            entries.firstOrNull { it.storageKey == key } ?: MINIMAL
    }
}

/**
 * Level-1 theme styles controlling fonts, shapes, and card design.
 */
enum class ShurStyleId(
    val storageKey: String,
    val displayName: String,
    val shortTag: String
) {
    DOT_MATRIX("dot_matrix", "Dot Matrix", "Dot-matrix & Doto"),
    BOLD_POSTER("bold_poster", "Bold Poster", "Condensed & bold"),
    RETRO_VINYL("retro_vinyl", "Retro Vinyl", "Cassette & vinyl"),
    WARM_PAPER("warm_paper", "Warm Paper", "Flat daylight");

    companion object {
        fun fromStorageKey(key: String?): ShurStyleId =
            entries.firstOrNull { it.storageKey == key } ?: WARM_PAPER

        fun fromStorageKeyOrNull(key: String?): ShurStyleId? =
            if (key.isNullOrBlank()) null else entries.firstOrNull { it.storageKey == key }
    }
}

/**
 * Level-2 color preset scoped to a specific [ShurStyleId].
 * Controls colors and dark/light polarity while the style owns fonts, shapes, and card design.
 */
data class ShurColorPresetSpec(
    val id: String,
    val styleId: ShurStyleId,
    val displayName: String,
    val shortDescription: String,
    val palette: ShurPalette,
    val isDark: Boolean
)

/**
 * Pure Kotlin ARGB color palette (0xFFRRGGBB) independent of Compose Color.
 */
data class ShurPalette(
    val accent: Long,
    val onAccent: Long,
    val accentContainer: Long,
    val onAccentContainer: Long,
    val accentText: Long,
    val primary: Long,
    val onPrimary: Long,
    val primaryContainer: Long,
    val onPrimaryContainer: Long,
    val secondary: Long,
    val onSecondary: Long,
    val secondaryContainer: Long,
    val onSecondaryContainer: Long,
    val tertiary: Long,
    val onTertiary: Long,
    val tertiaryContainer: Long,
    val onTertiaryContainer: Long,
    val error: Long,
    val onError: Long,
    val errorContainer: Long,
    val onErrorContainer: Long,
    val background: Long,
    val onBackground: Long,
    val surface: Long,
    val surfaceDim: Long,
    val surfaceBright: Long,
    val surfaceContainerLowest: Long,
    val surfaceContainerLow: Long,
    val surfaceContainer: Long,
    val surfaceContainerHigh: Long,
    val surfaceContainerHighest: Long,
    val onSurface: Long,
    val surfaceVariant: Long,
    val onSurfaceVariant: Long,
    val outline: Long,
    val outlineVariant: Long,
    val inverseSurface: Long,
    val inverseOnSurface: Long,
    val inversePrimary: Long
)

/**
 * Font role identifiers resolved to bundled platform fonts in the UI layer.
 */
enum class ShurFontRole {
    WIX_MADEFOR_DISPLAY,
    RADIO_CANADA_BIG,
    SOURCE_CODE_PRO,
    BARLOW_CONDENSED,
    COMMISSIONER,
    FRAGMENT_MONO,
    DOTO
}

data class ShurTypographySpec(
    val displayFont: ShurFontRole,
    val bodyFont: ShurFontRole,
    val monoFont: ShurFontRole,
    val headlineScale: Float = 1.0f,
    val uppercaseHeadlines: Boolean = false,
    val headlineLetterSpacingSp: Float = -0.4f
)

data class ShurShapeSpec(
    val smallRadiusDp: Int = 6,
    val mediumRadiusDp: Int = 16,
    val largeRadiusDp: Int = 20,
    val extraLargeRadiusDp: Int = 28,
    val pillRadiusDp: Int = 999,
    val cardBorderWidthDp: Float = 1f,
    val activeCardBorderWidthDp: Float = 2f
)

/**
 * Visual personality switches driven by the unified theme model.
 */
data class ShurStyleFlags(
    val isDark: Boolean,
    val isRetro: Boolean = false,
    val isPoster: Boolean = false,
    val isDot: Boolean = false,
    val dotMatrixBackground: Boolean = false,
    val outlinedControls: Boolean = false,
    val vinylArtwork: Boolean = false,
    val cassetteTimer: Boolean = false,
    val zeroPaddedTime: Boolean = false,
    val monoSubtitles: Boolean = false,
    val activeNavUsesOnSurfaceLabel: Boolean = false
)

/**
 * Single unified theme model holding colors, fonts, shapes, and style flags.
 */
data class ShurThemeSpec(
    val id: ShurThemeId,
    val displayName: String,
    val shortDescription: String,
    val palette: ShurPalette,
    val typography: ShurTypographySpec,
    val shapes: ShurShapeSpec = ShurShapeSpec(),
    val flags: ShurStyleFlags
)
