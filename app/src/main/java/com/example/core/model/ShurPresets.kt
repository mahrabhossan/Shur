package com.example.core.model

import kotlin.math.abs

/**
 * Exact theme definitions translated from the Shur Stitch design specs.
 * Pure Kotlin — reusable on Android, Desktop/Windows, or Compose Multiplatform.
 */
object ShurPresets {

    val Minimal = ShurThemeSpec(
        id = ShurThemeId.MINIMAL,
        displayName = "Warm Paper",
        shortDescription = "Daylight contrast",
        palette = ShurPalette(
            accent = 0xFFB84027,
            onAccent = 0xFFFFFFFF,
            accentContainer = 0xFFFCECE8,
            onAccentContainer = 0xFF5E1E12,
            accentText = 0xFFB84027,
            primary = 0xFF6C5B57,
            onPrimary = 0xFFFFF6F4,
            primaryContainer = 0xFFF5DDD9,
            onPrimaryContainer = 0xFF5E4E4B,
            secondary = 0xFF665D5B,
            onSecondary = 0xFFFFF7F6,
            secondaryContainer = 0xFFEDE0DD,
            onSecondaryContainer = 0xFF58504E,
            tertiary = 0xFF795560,
            onTertiary = 0xFFFFF7F7,
            tertiaryContainer = 0xFFF4C5D3,
            onTertiaryContainer = 0xFF5F3E49,
            error = 0xFF9E3F4E,
            onError = 0xFFFFF7F7,
            errorContainer = 0xFFFF8B9A,
            onErrorContainer = 0xFF782232,
            background = 0xFFFFF8F6,
            onBackground = 0xFF1D1B1A,
            surface = 0xFFFFF8F6,
            surfaceDim = 0xFFE3D7D5,
            surfaceBright = 0xFFFFFFFF,
            surfaceContainerLowest = 0xFFFFFFFF,
            surfaceContainerLow = 0xFFFAF2F0,
            surfaceContainer = 0xFFF5ECEA,
            surfaceContainerHigh = 0xFFF0E6E4,
            surfaceContainerHighest = 0xFFEBE0DE,
            onSurface = 0xFF1D1B1A,
            surfaceVariant = 0xFFEBE0DE,
            onSurfaceVariant = 0xFF5C5452,
            outline = 0xFF817977,
            outlineVariant = 0xFFD4CBC9,
            inverseSurface = 0xFF1D1B1A,
            inverseOnSurface = 0xFFFAF2F0,
            inversePrimary = 0xFFFEE6E1
        ),
        typography = ShurTypographySpec(
            displayFont = ShurFontRole.WIX_MADEFOR_DISPLAY,
            bodyFont = ShurFontRole.RADIO_CANADA_BIG,
            monoFont = ShurFontRole.SOURCE_CODE_PRO,
            headlineScale = 1.0f,
            uppercaseHeadlines = false,
            headlineLetterSpacingSp = -0.4f
        ),
        shapes = ShurShapeSpec(
            smallRadiusDp = 6,
            mediumRadiusDp = 16,
            largeRadiusDp = 20,
            extraLargeRadiusDp = 28
        ),
        flags = ShurStyleFlags(
            isDark = false,
            isRetro = false,
            isPoster = false,
            outlinedControls = false,
            vinylArtwork = false,
            cassetteTimer = false,
            zeroPaddedTime = false,
            monoSubtitles = false,
            activeNavUsesOnSurfaceLabel = false
        )
    )

    val Retro = ShurThemeSpec(
        id = ShurThemeId.RETRO,
        displayName = "Retro Vinyl",
        shortDescription = "Cream & burnt orange",
        palette = ShurPalette(
            accent = 0xFFB9410E,
            onAccent = 0xFFFFFFFF,
            accentContainer = 0xFFF7DFD4,
            onAccentContainer = 0xFF5C1E05,
            accentText = 0xFFB9410E,
            primary = 0xFF6E4730,
            onPrimary = 0xFFFFFFFF,
            primaryContainer = 0xFFEFE1CE,
            onPrimaryContainer = 0xFF3B2518,
            secondary = 0xFF5A4232,
            onSecondary = 0xFFFFFFFF,
            secondaryContainer = 0xFFE8DAC7,
            onSecondaryContainer = 0xFF3B2518,
            tertiary = 0xFF8C583A,
            onTertiary = 0xFFFFFFFF,
            tertiaryContainer = 0xFFF3E5D5,
            onTertiaryContainer = 0xFF4A2C1A,
            error = 0xFFA32424,
            onError = 0xFFFFFFFF,
            errorContainer = 0xFFFADADA,
            onErrorContainer = 0xFF6B1111,
            background = 0xFFF6EFE2,
            onBackground = 0xFF2B1D14,
            surface = 0xFFF6EFE2,
            surfaceDim = 0xFFE0D3BE,
            surfaceBright = 0xFFFBF7EE,
            surfaceContainerLowest = 0xFFFBF7EE,
            surfaceContainerLow = 0xFFF1E8D8,
            surfaceContainer = 0xFFEBE0CD,
            surfaceContainerHigh = 0xFFE4D7C3,
            surfaceContainerHighest = 0xFFDDD0BA,
            onSurface = 0xFF2B1D14,
            surfaceVariant = 0xFFE4D7C3,
            onSurfaceVariant = 0xFF5A4232,
            outline = 0xFF785E4D,
            outlineVariant = 0xFFC9B9A3,
            inverseSurface = 0xFF2B1D14,
            inverseOnSurface = 0xFFF6EFE2,
            inversePrimary = 0xFFE6B89C
        ),
        typography = ShurTypographySpec(
            displayFont = ShurFontRole.WIX_MADEFOR_DISPLAY,
            bodyFont = ShurFontRole.RADIO_CANADA_BIG,
            monoFont = ShurFontRole.SOURCE_CODE_PRO,
            headlineScale = 1.0f,
            uppercaseHeadlines = false,
            headlineLetterSpacingSp = -0.4f
        ),
        shapes = ShurShapeSpec(
            smallRadiusDp = 6,
            mediumRadiusDp = 16,
            largeRadiusDp = 20,
            extraLargeRadiusDp = 28
        ),
        flags = ShurStyleFlags(
            isDark = false,
            isRetro = true,
            isPoster = false,
            outlinedControls = true,
            vinylArtwork = true,
            cassetteTimer = true,
            zeroPaddedTime = true,
            monoSubtitles = true,
            activeNavUsesOnSurfaceLabel = false
        )
    )

    val Poster = ShurThemeSpec(
        id = ShurThemeId.POSTER,
        displayName = "Bold Poster",
        shortDescription = "Near-black & red",
        palette = ShurPalette(
            accent = 0xFFE62828,
            onAccent = 0xFF070707,
            accentContainer = 0xFF3B1010,
            onAccentContainer = 0xFFFFD6D6,
            accentText = 0xFFFFD6D6,
            primary = 0xFFF5F3EE,
            onPrimary = 0xFF111111,
            primaryContainer = 0xFF262626,
            onPrimaryContainer = 0xFFF5F3EE,
            secondary = 0xFFA8A49E,
            onSecondary = 0xFF111111,
            secondaryContainer = 0xFF242424,
            onSecondaryContainer = 0xFFE5E2DC,
            tertiary = 0xFFD4D0C8,
            onTertiary = 0xFF111111,
            tertiaryContainer = 0xFF2E2E2E,
            onTertiaryContainer = 0xFFF5F3EE,
            error = 0xFFFF6B6B,
            onError = 0xFF2B0505,
            errorContainer = 0xFF5C1414,
            onErrorContainer = 0xFFFFD6D6,
            background = 0xFF111111,
            onBackground = 0xFFF5F3EE,
            surface = 0xFF111111,
            surfaceDim = 0xFF0B0B0B,
            surfaceBright = 0xFF2A2A2A,
            surfaceContainerLowest = 0xFF0D0D0D,
            surfaceContainerLow = 0xFF181818,
            surfaceContainer = 0xFF202020,
            surfaceContainerHigh = 0xFF282828,
            surfaceContainerHighest = 0xFF303030,
            onSurface = 0xFFF5F3EE,
            surfaceVariant = 0xFF262626,
            onSurfaceVariant = 0xFFB0ACA5,
            outline = 0xFF85817B,
            outlineVariant = 0xFF363636,
            inverseSurface = 0xFFF5F3EE,
            inverseOnSurface = 0xFF111111,
            inversePrimary = 0xFFE62828
        ),
        typography = ShurTypographySpec(
            displayFont = ShurFontRole.BARLOW_CONDENSED,
            bodyFont = ShurFontRole.COMMISSIONER,
            monoFont = ShurFontRole.FRAGMENT_MONO,
            headlineScale = 1.15f,
            uppercaseHeadlines = true,
            headlineLetterSpacingSp = 0.2f
        ),
        shapes = ShurShapeSpec(
            smallRadiusDp = 6,
            mediumRadiusDp = 16,
            largeRadiusDp = 20,
            extraLargeRadiusDp = 28
        ),
        flags = ShurStyleFlags(
            isDark = true,
            isRetro = false,
            isPoster = true,
            outlinedControls = false,
            vinylArtwork = false,
            cassetteTimer = false,
            zeroPaddedTime = false,
            monoSubtitles = false,
            activeNavUsesOnSurfaceLabel = true
        )
    )

    val DotLight = ShurThemeSpec(
        id = ShurThemeId.DOT_LIGHT,
        displayName = "Dot Light",
        shortDescription = "Dot matrix & red",
        palette = ShurPalette(
            accent = 0xFFD71920,
            onAccent = 0xFFFFFFFF,
            accentContainer = 0xFFFCE8E9,
            onAccentContainer = 0xFF8C0D12,
            accentText = 0xFFD71920,
            primary = 0xFF111111,
            onPrimary = 0xFFFFFFFF,
            primaryContainer = 0xFFF2F2F2,
            onPrimaryContainer = 0xFF111111,
            secondary = 0xFF5E5E5E,
            onSecondary = 0xFFFFFFFF,
            secondaryContainer = 0xFFF2F2F2,
            onSecondaryContainer = 0xFF222222,
            tertiary = 0xFFD71920,
            onTertiary = 0xFFFFFFFF,
            tertiaryContainer = 0xFFFCE8E9,
            onTertiaryContainer = 0xFF8C0D12,
            error = 0xFFB3261E,
            onError = 0xFFFFFFFF,
            errorContainer = 0xFFF9DEDC,
            onErrorContainer = 0xFF410E0B,
            background = 0xFFFFFFFF,
            onBackground = 0xFF111111,
            surface = 0xFFFFFFFF,
            surfaceDim = 0xFFEBEBEB,
            surfaceBright = 0xFFFFFFFF,
            surfaceContainerLowest = 0xFFFFFFFF,
            surfaceContainerLow = 0xFFFFFFFF,
            surfaceContainer = 0xFFF4F4F4,
            surfaceContainerHigh = 0xFFEDEDED,
            surfaceContainerHighest = 0xFFE3E3E3,
            onSurface = 0xFF111111,
            surfaceVariant = 0xFFEDEDED,
            onSurfaceVariant = 0xFF5E5E5E,
            outline = 0xFFD1D1D1,
            outlineVariant = 0xFFE0E0E0,
            inverseSurface = 0xFF111111,
            inverseOnSurface = 0xFFF5F5F5,
            inversePrimary = 0xFFE62129
        ),
        typography = ShurTypographySpec(
            displayFont = ShurFontRole.DOTO,
            bodyFont = ShurFontRole.RADIO_CANADA_BIG,
            monoFont = ShurFontRole.SOURCE_CODE_PRO,
            headlineScale = 1.06f,
            uppercaseHeadlines = false,
            headlineLetterSpacingSp = 0.0f
        ),
        shapes = ShurShapeSpec(
            smallRadiusDp = 10,
            mediumRadiusDp = 24,
            largeRadiusDp = 28,
            extraLargeRadiusDp = 32
        ),
        flags = ShurStyleFlags(
            isDark = false,
            isRetro = false,
            isPoster = false,
            isDot = true,
            dotMatrixBackground = true,
            outlinedControls = true,
            vinylArtwork = false,
            cassetteTimer = false,
            zeroPaddedTime = false,
            monoSubtitles = false,
            activeNavUsesOnSurfaceLabel = false
        )
    )

    val DotDark = ShurThemeSpec(
        id = ShurThemeId.DOT_DARK,
        displayName = "Dot Dark",
        shortDescription = "Black matrix & red",
        palette = ShurPalette(
            accent = 0xFFE62129,
            onAccent = 0xFFFFFFFF,
            accentContainer = 0xFF3A1013,
            onAccentContainer = 0xFFFFD6D8,
            accentText = 0xFFFF5C62,
            primary = 0xFFF5F5F5,
            onPrimary = 0xFF0A0A0A,
            primaryContainer = 0xFF1E1E1E,
            onPrimaryContainer = 0xFFF5F5F5,
            secondary = 0xFFA6A6A6,
            onSecondary = 0xFF0A0A0A,
            secondaryContainer = 0xFF222222,
            onSecondaryContainer = 0xFFEDEDED,
            tertiary = 0xFFE62129,
            onTertiary = 0xFFFFFFFF,
            tertiaryContainer = 0xFF3A1013,
            onTertiaryContainer = 0xFFFFD6D8,
            error = 0xFFFF6B6B,
            onError = 0xFF2B0505,
            errorContainer = 0xFF5C1414,
            onErrorContainer = 0xFFFFD6D6,
            background = 0xFF0A0A0A,
            onBackground = 0xFFF5F5F5,
            surface = 0xFF0A0A0A,
            surfaceDim = 0xFF050505,
            surfaceBright = 0xFF262626,
            surfaceContainerLowest = 0xFF0E0E0E,
            surfaceContainerLow = 0xFF141414,
            surfaceContainer = 0xFF1C1C1C,
            surfaceContainerHigh = 0xFF242424,
            surfaceContainerHighest = 0xFF2E2E2E,
            onSurface = 0xFFF5F5F5,
            surfaceVariant = 0xFF222222,
            onSurfaceVariant = 0xFFA3A3A3,
            outline = 0xFF3D3D3D,
            outlineVariant = 0xFF2B2B2B,
            inverseSurface = 0xFFF5F5F5,
            inverseOnSurface = 0xFF0A0A0A,
            inversePrimary = 0xFFD71920
        ),
        typography = ShurTypographySpec(
            displayFont = ShurFontRole.DOTO,
            bodyFont = ShurFontRole.RADIO_CANADA_BIG,
            monoFont = ShurFontRole.SOURCE_CODE_PRO,
            headlineScale = 1.06f,
            uppercaseHeadlines = false,
            headlineLetterSpacingSp = 0.0f
        ),
        shapes = ShurShapeSpec(
            smallRadiusDp = 10,
            mediumRadiusDp = 24,
            largeRadiusDp = 28,
            extraLargeRadiusDp = 32
        ),
        flags = ShurStyleFlags(
            isDark = true,
            isRetro = false,
            isPoster = false,
            isDot = true,
            dotMatrixBackground = true,
            outlinedControls = true,
            vinylArtwork = false,
            cassetteTimer = false,
            zeroPaddedTime = false,
            monoSubtitles = false,
            activeNavUsesOnSurfaceLabel = false
        )
    )

    /**
     * Resolves the active ShurThemeSpec given the user's selected mode and current local hour (0..23).
     * Auto mode uses Minimal by day (06:00–18:59) and Poster at night (19:00–05:59).
     */
    fun resolveEffectiveTheme(
        selectedId: ShurThemeId,
        hourOfDay: Int,
        customTheme: ShurThemeSpec?
    ): ShurThemeSpec = when (selectedId) {
        ShurThemeId.MINIMAL -> Minimal
        ShurThemeId.RETRO -> Retro
        ShurThemeId.POSTER -> Poster
        ShurThemeId.DOT_LIGHT -> DotLight
        ShurThemeId.DOT_DARK -> DotDark
        ShurThemeId.AUTO -> if (hourOfDay in 6..18) Minimal else Poster
        ShurThemeId.CUSTOM -> customTheme ?: Minimal
    }

    fun isDaytime(hourOfDay: Int): Boolean = hourOfDay in 6..18

    // --- Two-Level Style & Color Preset Catalog ---

    val DotMatrixPresets: List<ShurColorPresetSpec> = listOf(
        ShurColorPresetSpec(
            id = "dot_matrix",
            styleId = ShurStyleId.DOT_MATRIX,
            displayName = "Dot Matrix",
            shortDescription = "Monochrome & red",
            palette = DotLight.palette,
            isDark = false
        ),
        ShurColorPresetSpec(
            id = "dot_warm_paper",
            styleId = ShurStyleId.DOT_MATRIX,
            displayName = "Warm Paper",
            shortDescription = "Daylight contrast",
            palette = buildPalette(
                dark = false,
                surface = 0xFFEEECE9,
                container = 0xFFF7F6F4,
                onSurface = 0xFF181716,
                onSurfaceVariant = 0xFF5A5653,
                outline = 0xFFCFCBC6,
                accent = 0xFFD71920,
                onAccent = 0xFFFFFFFF
            ),
            isDark = false
        ),
        ShurColorPresetSpec(
            id = "dot_bold_poster",
            styleId = ShurStyleId.DOT_MATRIX,
            displayName = "Bold Poster",
            shortDescription = "Near-black & red",
            palette = DotDark.palette,
            isDark = true
        ),
        ShurColorPresetSpec(
            id = "dot_charcoal_ink",
            styleId = ShurStyleId.DOT_MATRIX,
            displayName = "Charcoal Ink",
            shortDescription = "Soft neutral",
            palette = buildPalette(
                dark = true,
                surface = 0xFF222222,
                container = 0xFF2D2D2D,
                onSurface = 0xFFF2F2F2,
                onSurfaceVariant = 0xFFAEAEAE,
                outline = 0xFF474747,
                accent = 0xFFD4D4D4,
                onAccent = 0xFF1A1A1A
            ),
            isDark = true
        )
    )

    val BoldPosterPresets: List<ShurColorPresetSpec> = listOf(
        ShurColorPresetSpec(
            id = "poster_bold_poster",
            styleId = ShurStyleId.BOLD_POSTER,
            displayName = "Bold Poster",
            shortDescription = "Near-black & red",
            palette = Poster.palette,
            isDark = true
        ),
        ShurColorPresetSpec(
            id = "poster_warm_paper",
            styleId = ShurStyleId.BOLD_POSTER,
            displayName = "Warm Paper",
            shortDescription = "Daylight contrast",
            palette = buildPalette(
                dark = false,
                surface = 0xFFECEAE6,
                container = 0xFFF6F4F1,
                onSurface = 0xFF151515,
                onSurfaceVariant = 0xFF56534F,
                outline = 0xFFC8C4BE,
                accent = 0xFFE62828,
                onAccent = 0xFFFFFFFF
            ),
            isDark = false
        ),
        ShurColorPresetSpec(
            id = "poster_retro_vinyl",
            styleId = ShurStyleId.BOLD_POSTER,
            displayName = "Retro Vinyl",
            shortDescription = "Cream & burnt orange",
            palette = buildPalette(
                dark = false,
                surface = 0xFFF5F3EE,
                container = 0xFFFFFFFF,
                onSurface = 0xFF141414,
                onSurfaceVariant = 0xFF585550,
                outline = 0xFFCFCBC2,
                accent = 0xFF1A1A1A,
                onAccent = 0xFFF5F3EE
            ),
            isDark = false
        ),
        ShurColorPresetSpec(
            id = "poster_charcoal_ink",
            styleId = ShurStyleId.BOLD_POSTER,
            displayName = "Charcoal Ink",
            shortDescription = "Soft neutral",
            palette = buildPalette(
                dark = true,
                surface = 0xFF242424,
                container = 0xFF2F2F2F,
                onSurface = 0xFFF2F0EC,
                onSurfaceVariant = 0xFFB0ACA6,
                outline = 0xFF474542,
                accent = 0xFFD8D5CF,
                onAccent = 0xFF181818
            ),
            isDark = true
        )
    )

    val RetroVinylPresets: List<ShurColorPresetSpec> = listOf(
        ShurColorPresetSpec(
            id = "retro_vinyl",
            styleId = ShurStyleId.RETRO_VINYL,
            displayName = "Retro Vinyl",
            shortDescription = "Cream & orange",
            palette = Retro.palette,
            isDark = false
        ),
        ShurColorPresetSpec(
            id = "retro_espresso_deck",
            styleId = ShurStyleId.RETRO_VINYL,
            displayName = "Espresso Deck",
            shortDescription = "Dark walnut",
            palette = buildPalette(
                dark = true,
                surface = 0xFF1B140E,
                container = 0xFF271D15,
                onSurface = 0xFFF5EBDC,
                onSurfaceVariant = 0xFFC5B39E,
                outline = 0xFF4A3829,
                accent = 0xFFC44612,
                onAccent = 0xFFFFFFFF
            ),
            isDark = true
        ),
        ShurColorPresetSpec(
            id = "retro_kraft_sleeve",
            styleId = ShurStyleId.RETRO_VINYL,
            displayName = "Kraft Sleeve",
            shortDescription = "Warm tan",
            palette = buildPalette(
                dark = false,
                surface = 0xFFEDE2D0,
                container = 0xFFF5ECE0,
                onSurface = 0xFF2C1F15,
                onSurfaceVariant = 0xFF634D3C,
                outline = 0xFFCBBAA2,
                accent = 0xFF724A34,
                onAccent = 0xFFFFFFFF
            ),
            isDark = false
        ),
        ShurColorPresetSpec(
            id = "retro_chrome_c60",
            styleId = ShurStyleId.RETRO_VINYL,
            displayName = "Chrome C-60",
            shortDescription = "Studio brown",
            palette = buildPalette(
                dark = true,
                surface = 0xFF2D241E,
                container = 0xFF392E27,
                onSurface = 0xFFF3E7D8,
                onSurfaceVariant = 0xFFC8B4A1,
                outline = 0xFF56473C,
                accent = 0xFFE3A988,
                onAccent = 0xFF261811
            ),
            isDark = true
        )
    )

    val WarmPaperPresets: List<ShurColorPresetSpec> = listOf(
        ShurColorPresetSpec(
            id = "paper_warm_paper",
            styleId = ShurStyleId.WARM_PAPER,
            displayName = "Warm Paper",
            shortDescription = "Daylight contrast",
            palette = Minimal.palette,
            isDark = false
        ),
        ShurColorPresetSpec(
            id = "paper_late_library",
            styleId = ShurStyleId.WARM_PAPER,
            displayName = "Late Library",
            shortDescription = "Low-glare dark",
            palette = buildPalette(
                dark = true,
                surface = 0xFF131110,
                container = 0xFF1F1B1A,
                onSurface = 0xFFF2EAE6,
                onSurfaceVariant = 0xFFB8ACA6,
                outline = 0xFF3B3330,
                accent = 0xFFBA4228,
                onAccent = 0xFFFFFFFF
            ),
            isDark = true
        ),
        ShurColorPresetSpec(
            id = "paper_linen_sand",
            styleId = ShurStyleId.WARM_PAPER,
            displayName = "Linen Sand",
            shortDescription = "Muted sepia",
            palette = buildPalette(
                dark = false,
                surface = 0xFFF4E4E1,
                container = 0xFFFBF0EE,
                onSurface = 0xFF2E2422,
                onSurfaceVariant = 0xFF6B5B57,
                outline = 0xFFD5C1BD,
                accent = 0xFF6C5B57,
                onAccent = 0xFFFFFFFF
            ),
            isDark = false
        ),
        ShurColorPresetSpec(
            id = "paper_charcoal_ink",
            styleId = ShurStyleId.WARM_PAPER,
            displayName = "Charcoal Ink",
            shortDescription = "Soft neutral",
            palette = buildPalette(
                dark = true,
                surface = 0xFF252220,
                container = 0xFF302C2A,
                onSurface = 0xFFF3ECEA,
                onSurfaceVariant = 0xFFBBAEAA,
                outline = 0xFF4A4340,
                accent = 0xFFFFD0DA,
                onAccent = 0xFF2C1219
            ),
            isDark = true
        )
    )

    fun presetsForStyle(styleId: ShurStyleId): List<ShurColorPresetSpec> = when (styleId) {
        ShurStyleId.DOT_MATRIX -> DotMatrixPresets
        ShurStyleId.BOLD_POSTER -> BoldPosterPresets
        ShurStyleId.RETRO_VINYL -> RetroVinylPresets
        ShurStyleId.WARM_PAPER -> WarmPaperPresets
    }

    fun defaultPresetIdForStyle(styleId: ShurStyleId): String =
        presetsForStyle(styleId).first().id

    fun styleBaseSpec(styleId: ShurStyleId): ShurThemeSpec = when (styleId) {
        ShurStyleId.DOT_MATRIX -> DotLight
        ShurStyleId.BOLD_POSTER -> Poster
        ShurStyleId.RETRO_VINYL -> Retro
        ShurStyleId.WARM_PAPER -> Minimal
    }

    fun resolveStyledTheme(
        styleId: ShurStyleId,
        presetId: String?
    ): ShurThemeSpec {
        val presets = presetsForStyle(styleId)
        val preset = presets.firstOrNull { it.id == presetId } ?: presets.first()
        val base = styleBaseSpec(styleId)
        return ShurThemeSpec(
            id = legacyThemeIdForStyleAndPreset(styleId, preset.isDark),
            displayName = preset.displayName,
            shortDescription = preset.shortDescription,
            palette = preset.palette,
            typography = base.typography,
            shapes = base.shapes,
            flags = base.flags.copy(
                isDark = preset.isDark,
                activeNavUsesOnSurfaceLabel = styleId == ShurStyleId.BOLD_POSTER && preset.isDark
            )
        )
    }

    fun applyStyleToCustomTheme(
        customSpec: ShurThemeSpec,
        styleId: ShurStyleId
    ): ShurThemeSpec {
        val base = styleBaseSpec(styleId)
        return customSpec.copy(
            typography = base.typography,
            shapes = base.shapes,
            flags = base.flags.copy(
                isDark = customSpec.flags.isDark,
                activeNavUsesOnSurfaceLabel = styleId == ShurStyleId.BOLD_POSTER && customSpec.flags.isDark
            )
        )
    }

    fun defaultStyleAndPresetForLegacyId(themeId: ShurThemeId): Pair<ShurStyleId, String> = when (themeId) {
        ShurThemeId.DOT_LIGHT -> ShurStyleId.DOT_MATRIX to "dot_matrix"
        ShurThemeId.DOT_DARK -> ShurStyleId.DOT_MATRIX to "dot_bold_poster"
        ShurThemeId.POSTER -> ShurStyleId.BOLD_POSTER to "poster_bold_poster"
        ShurThemeId.RETRO -> ShurStyleId.RETRO_VINYL to "retro_vinyl"
        ShurThemeId.MINIMAL, ShurThemeId.AUTO, ShurThemeId.CUSTOM -> ShurStyleId.WARM_PAPER to "paper_warm_paper"
    }

    fun legacyThemeIdForStyleAndPreset(styleId: ShurStyleId, isDark: Boolean): ShurThemeId = when (styleId) {
        ShurStyleId.DOT_MATRIX -> if (isDark) ShurThemeId.DOT_DARK else ShurThemeId.DOT_LIGHT
        ShurStyleId.BOLD_POSTER -> ShurThemeId.POSTER
        ShurStyleId.RETRO_VINYL -> ShurThemeId.RETRO
        ShurStyleId.WARM_PAPER -> ShurThemeId.MINIMAL
    }

    /**
     * Pure Kotlin parser that converts a natural-language theme prompt into a real, high-contrast
     * ShurThemeSpec saved locally. Supports keywords and optional #RRGGBB hex codes.
     */
    fun parseCustomThemePrompt(rawPrompt: String): ShurThemeSpec {
        val clean = rawPrompt.trim().ifEmpty { "Chalkboard slate with warm cream text" }
        val lower = clean.lowercase()

        // Match an explicit hex accent if the user typed one
        val hexRegex = Regex("#([0-9a-fA-F]{6})")
        val matchedHex = hexRegex.find(clean)?.groupValues?.get(1)?.let {
            ("FF$it").toLong(16)
        }

        val isDark = listOf(
            "dark", "night", "black", "slate", "chalkboard", "charcoal",
            "midnight", "espresso", "walnut", "obsidian", "noir", "deep", "dusk"
        ).any { it in lower } && !listOf("light", "daylight", "paper", "cream surface", "ivory").any { it in lower }

        val palette = when {
            "chalkboard" in lower || "slate" in lower -> buildPalette(
                dark = true,
                surface = 0xFF1D2426,
                container = 0xFF273033,
                onSurface = 0xFFF4EFE4,
                onSurfaceVariant = 0xFFB8C2C0,
                outline = 0xFF435154,
                accent = matchedHex ?: 0xFFE29D52,
                onAccent = 0xFF1A140C
            )
            "ocean" in lower || "sea" in lower || "teal" in lower || "blue" in lower -> if (isDark) {
                buildPalette(
                    dark = true,
                    surface = 0xFF0E1B24,
                    container = 0xFF172A36,
                    onSurface = 0xFFEBF3F7,
                    onSurfaceVariant = 0xFF9EB4C2,
                    outline = 0xFF2E4858,
                    accent = matchedHex ?: 0xFF3FA7B8,
                    onAccent = 0xFF07161B
                )
            } else {
                buildPalette(
                    dark = false,
                    surface = 0xFFF2F7F9,
                    container = 0xFFE2ECEF,
                    onSurface = 0xFF15252B,
                    onSurfaceVariant = 0xFF4E626A,
                    outline = 0xFFBACAD0,
                    accent = matchedHex ?: 0xFF1B6B7D,
                    onAccent = 0xFFFFFFFF
                )
            }
            "forest" in lower || "moss" in lower || "sage" in lower || "green" in lower || "mint" in lower -> if (isDark) {
                buildPalette(
                    dark = true,
                    surface = 0xFF141D17,
                    container = 0xFF1E2B22,
                    onSurface = 0xFFEDF2EA,
                    onSurfaceVariant = 0xFFAAB8AC,
                    outline = 0xFF36483B,
                    accent = matchedHex ?: 0xFF77B37C,
                    onAccent = 0xFF0E1A10
                )
            } else {
                buildPalette(
                    dark = false,
                    surface = 0xFFF4F7F2,
                    container = 0xFFE4ECE0,
                    onSurface = 0xFF1B261C,
                    onSurfaceVariant = 0xFF516052,
                    outline = 0xFFBECBB9,
                    accent = matchedHex ?: 0xFF3D6E47,
                    onAccent = 0xFFFFFFFF
                )
            }
            "walnut" in lower || "espresso" in lower || "coffee" in lower || "amber" in lower || "70s" in lower -> if (isDark) {
                buildPalette(
                    dark = true,
                    surface = 0xFF1E140E,
                    container = 0xFF2E2018,
                    onSurface = 0xFFF3E8D8,
                    onSurfaceVariant = 0xFFCBB8A4,
                    outline = 0xFF5A4232,
                    accent = matchedHex ?: 0xFFD97B38,
                    onAccent = 0xFF1E1007
                )
            } else {
                buildPalette(
                    dark = false,
                    surface = 0xFFF5ECDF,
                    container = 0xFFE8DAC6,
                    onSurface = 0xFF2B1D14,
                    onSurfaceVariant = 0xFF5A4232,
                    outline = 0xFFC9B9A3,
                    accent = matchedHex ?: 0xFF9C421A,
                    onAccent = 0xFFFFFFFF
                )
            }
            "rose" in lower || "pink" in lower || "lavender" in lower || "violet" in lower || "indigo" in lower -> if (isDark) {
                buildPalette(
                    dark = true,
                    surface = 0xFF1B1521,
                    container = 0xFF281F31,
                    onSurface = 0xFFF3ECF7,
                    onSurfaceVariant = 0xFFBCADC7,
                    outline = 0xFF453652,
                    accent = matchedHex ?: 0xFFD97C9B,
                    onAccent = 0xFF240B14
                )
            } else {
                buildPalette(
                    dark = false,
                    surface = 0xFFFAF4F6,
                    container = 0xFFEEE3E8,
                    onSurface = 0xFF261C21,
                    onSurfaceVariant = 0xFF63525B,
                    outline = 0xFFD5C4CC,
                    accent = matchedHex ?: 0xFF9E4463,
                    onAccent = 0xFFFFFFFF
                )
            }
            isDark -> buildPalette(
                dark = true,
                surface = 0xFF141414,
                container = 0xFF222222,
                onSurface = 0xFFF5F1EB,
                onSurfaceVariant = 0xFFB5B0A8,
                outline = 0xFF3E3B37,
                accent = matchedHex ?: 0xFFE63946,
                onAccent = 0xFF0A0A0A
            )
            else -> {
                val hash = abs(clean.hashCode())
                val accents = listOf(0xFFB84027L, 0xFF2C6E73L, 0xFF6A4E80L, 0xFF8C5A2BL, 0xFF3B6E4CL)
                buildPalette(
                    dark = false,
                    surface = 0xFFFAF5F0,
                    container = 0xFFEDE5DC,
                    onSurface = 0xFF1E1B18,
                    onSurfaceVariant = 0xFF5D564F,
                    outline = 0xFFD1C7BC,
                    accent = matchedHex ?: accents[hash % accents.size],
                    onAccent = 0xFFFFFFFF
                )
            }
        }

        val retroMood = listOf("vinyl", "tape", "cassette", "turntable", "70s", "analog", "retro").any { it in lower }
        val posterMood = listOf("poster", "bold", "matte", "brutalist", "uppercase").any { it in lower }

        val title = clean.split(" ")
            .filter { it.isNotBlank() }
            .take(2)
            .joinToString(" ") { word -> word.replaceFirstChar { it.uppercaseChar() } }
            .ifBlank { "Custom" }

        return ShurThemeSpec(
            id = ShurThemeId.CUSTOM,
            displayName = title,
            shortDescription = if (isDark) "Custom dark" else "Custom light",
            palette = palette,
            typography = if (posterMood) Poster.typography else Minimal.typography,
            shapes = Minimal.shapes,
            flags = ShurStyleFlags(
                isDark = isDark,
                isRetro = retroMood,
                isPoster = posterMood,
                outlinedControls = retroMood,
                vinylArtwork = retroMood,
                cassetteTimer = retroMood,
                zeroPaddedTime = retroMood,
                monoSubtitles = retroMood,
                activeNavUsesOnSurfaceLabel = isDark
            )
        )
    }

    private fun buildPalette(
        dark: Boolean,
        surface: Long,
        container: Long,
        onSurface: Long,
        onSurfaceVariant: Long,
        outline: Long,
        accent: Long,
        onAccent: Long
    ): ShurPalette {
        val lowest = if (dark) blend(surface, 0xFF000000, 0.25f) else 0xFFFFFFFF
        val low = blend(surface, container, 0.45f)
        val high = blend(container, onSurface, 0.06f)
        val highest = blend(container, onSurface, 0.12f)
        val accentContainer = blend(surface, accent, if (dark) 0.26f else 0.14f)
        val onAccentContainer = if (dark) blend(accent, 0xFFFFFFFF, 0.72f) else blend(accent, 0xFF000000, 0.45f)
        val accentText = if (dark) blend(accent, 0xFFFFFFFF, 0.55f) else accent

        return ShurPalette(
            accent = accent,
            onAccent = onAccent,
            accentContainer = accentContainer,
            onAccentContainer = onAccentContainer,
            accentText = accentText,
            primary = if (dark) blend(onSurface, surface, 0.15f) else blend(onSurface, surface, 0.3f),
            onPrimary = if (dark) surface else 0xFFFFFFFF,
            primaryContainer = container,
            onPrimaryContainer = onSurface,
            secondary = onSurfaceVariant,
            onSecondary = surface,
            secondaryContainer = high,
            onSecondaryContainer = onSurface,
            tertiary = accent,
            onTertiary = onAccent,
            tertiaryContainer = accentContainer,
            onTertiaryContainer = onAccentContainer,
            error = if (dark) 0xFFEC7C8A else 0xFF9E3F4E,
            onError = if (dark) 0xFF490013 else 0xFFFFFFFF,
            errorContainer = if (dark) 0xFF7F2737 else 0xFFFFDAD6,
            onErrorContainer = if (dark) 0xFFFFB3BC else 0xFF410002,
            background = surface,
            onBackground = onSurface,
            surface = surface,
            surfaceDim = lowest,
            surfaceBright = highest,
            surfaceContainerLowest = lowest,
            surfaceContainerLow = low,
            surfaceContainer = container,
            surfaceContainerHigh = high,
            surfaceContainerHighest = highest,
            onSurface = onSurface,
            surfaceVariant = high,
            onSurfaceVariant = onSurfaceVariant,
            outline = onSurfaceVariant,
            outlineVariant = outline,
            inverseSurface = onSurface,
            inverseOnSurface = surface,
            inversePrimary = accent
        )
    }

    private fun blend(c1: Long, c2: Long, ratio: Float): Long {
        val t = ratio.coerceIn(0f, 1f)
        val r1 = (c1 shr 16) and 0xFF
        val g1 = (c1 shr 8) and 0xFF
        val b1 = c1 and 0xFF
        val r2 = (c2 shr 16) and 0xFF
        val g2 = (c2 shr 8) and 0xFF
        val b2 = c2 and 0xFF
        val r = (r1 + (r2 - r1) * t).toLong().coerceIn(0, 255)
        val g = (g1 + (g2 - g1) * t).toLong().coerceIn(0, 255)
        val b = (b1 + (b2 - b1) * t).toLong().coerceIn(0, 255)
        return (0xFFL shl 24) or (r shl 16) or (g shl 8) or b
    }
}
