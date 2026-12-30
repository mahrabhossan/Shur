package com.example.core.model

import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow

/**
 * Validated custom theme generated from Gemini JSON.
 * Every field matches what the app saves locally for offline use.
 */
data class GeneratedThemeDraft(
    val id: String,
    val name: String,
    val description: String,
    val isDark: Boolean,
    val surfaceHex: String,
    val surfaceContainerHex: String,
    val onSurfaceHex: String,
    val onSurfaceVariantHex: String,
    val accentHex: String,
    val onAccentHex: String,
    val outlineHex: String,
    val fontRole: ShurFontRole,
    val cornerRadiusDp: Int,
    val styleId: ShurStyleId? = null
)

/**
 * WCAG 2.1 contrast ratios calculated for key foreground/background text pairs.
 */
data class ThemeContrastReport(
    val onSurfaceContrast: Double,
    val onContainerContrast: Double,
    val onAccentContrast: Double,
    val mutedTextContrast: Double
) {
    val passesAll: Boolean
        get() = onSurfaceContrast >= CustomThemeJsonEngine.MIN_TEXT_CONTRAST &&
            onContainerContrast >= CustomThemeJsonEngine.MIN_TEXT_CONTRAST &&
            onAccentContrast >= CustomThemeJsonEngine.MIN_TEXT_CONTRAST &&
            mutedTextContrast >= CustomThemeJsonEngine.MIN_MUTED_CONTRAST
}

sealed interface CustomThemeValidationResult {
    data class Valid(
        val draft: GeneratedThemeDraft,
        val spec: ShurThemeSpec,
        val contrast: ThemeContrastReport
    ) : CustomThemeValidationResult

    data class Invalid(
        val reason: String,
        val contrast: ThemeContrastReport? = null,
        val rawJson: String = ""
    ) : CustomThemeValidationResult
}

/**
 * Pure Kotlin validator & builder for Gemini-generated theme JSON.
 *
 * Enforces:
 * - Strict #RRGGBB hex colours for every required colour role
 * - Exactly one font from the app's bundled res/font/ families
 * - Corner radius inside 0..28 dp
 * - WCAG 2.1 contrast >= 4.5:1 for primary/container/button text and >= 3.5:1 for muted text
 */
object CustomThemeJsonEngine {

    const val MIN_TEXT_CONTRAST = 4.5
    const val MIN_MUTED_CONTRAST = 3.5
    const val MIN_CORNER_RADIUS_DP = 0
    const val MAX_CORNER_RADIUS_DP = 28

    // Friendly names shown in UI and allowed in the Gemini JSON enum.
    val BUNDLED_FONT_LABELS: Map<ShurFontRole, String> = mapOf(
        ShurFontRole.WIX_MADEFOR_DISPLAY to "Wix Madefor Display",
        ShurFontRole.RADIO_CANADA_BIG to "Radio Canada Big",
        ShurFontRole.SOURCE_CODE_PRO to "Source Code Pro",
        ShurFontRole.BARLOW_CONDENSED to "Barlow Condensed",
        ShurFontRole.COMMISSIONER to "Commissioner",
        ShurFontRole.FRAGMENT_MONO to "Fragment Mono",
        ShurFontRole.DOTO to "Doto"
    )

    val ALLOWED_FONT_KEYS: List<String> = ShurFontRole.entries.map { it.name }

    private val HEX_COLOR_REGEX = Regex("^#[0-9A-Fa-f]{6}$")

    /**
     * Parses a raw JSON object string directly (no markdown fence stripping),
     * validates colours, font, corner radius, and text contrast, and builds a [ShurThemeSpec].
     */
    fun validateAndBuild(
        rawJson: String,
        idOverride: String? = null
    ): CustomThemeValidationResult {
        val trimmed = rawJson.trim()
        if (!trimmed.startsWith("{") || !trimmed.endsWith("}")) {
            return CustomThemeValidationResult.Invalid(
                reason = "Response was not a raw JSON object.",
                rawJson = trimmed
            )
        }

        val fields = parseFlatJsonObject(trimmed)
            ?: return CustomThemeValidationResult.Invalid(
                reason = "Could not parse theme JSON structure.",
                rawJson = trimmed
            )

        val name = (fields["name"] as? String)?.trim().orEmpty()
        if (name.isEmpty()) {
            return CustomThemeValidationResult.Invalid("Missing theme name.", rawJson = trimmed)
        }

        val description = (fields["description"] as? String)?.trim().orEmpty().ifEmpty { "Custom theme" }
        val isDark = fields["isDark"] as? Boolean
            ?: return CustomThemeValidationResult.Invalid("Missing or invalid isDark boolean.", rawJson = trimmed)

        val surfaceHex = validateHex(fields, "surface", trimmed)
            ?: return missingHexError("surface", trimmed)
        val surfaceContainerHex = validateHex(fields, "surfaceContainer", trimmed)
            ?: return missingHexError("surfaceContainer", trimmed)
        val onSurfaceHex = validateHex(fields, "onSurface", trimmed)
            ?: return missingHexError("onSurface", trimmed)
        val onSurfaceVariantHex = validateHex(fields, "onSurfaceVariant", trimmed)
            ?: return missingHexError("onSurfaceVariant", trimmed)
        val accentHex = validateHex(fields, "accent", trimmed)
            ?: return missingHexError("accent", trimmed)
        val onAccentHex = validateHex(fields, "onAccent", trimmed)
            ?: return missingHexError("onAccent", trimmed)
        val outlineHex = validateHex(fields, "outline", trimmed)
            ?: return missingHexError("outline", trimmed)

        val fontRaw = (fields["font"] as? String)?.trim()?.uppercase().orEmpty()
        val fontRole = ShurFontRole.entries.firstOrNull { it.name == fontRaw }
            ?: return CustomThemeValidationResult.Invalid(
                reason = "Unsupported font '$fontRaw'. Must be one of the bundled fonts.",
                rawJson = trimmed
            )

        val radiusRaw = fields["cornerRadiusDp"] as? Number
            ?: return CustomThemeValidationResult.Invalid(
                reason = "Missing or invalid cornerRadiusDp integer.",
                rawJson = trimmed
            )
        val radiusDp = radiusRaw.toInt()
        if (radiusDp !in MIN_CORNER_RADIUS_DP..MAX_CORNER_RADIUS_DP) {
            return CustomThemeValidationResult.Invalid(
                reason = "Corner radius ${radiusDp}dp is outside $MIN_CORNER_RADIUS_DP..${MAX_CORNER_RADIUS_DP}dp.",
                rawJson = trimmed
            )
        }

        val surface = parseHexArgb(surfaceHex)
        val container = parseHexArgb(surfaceContainerHex)
        val onSurface = parseHexArgb(onSurfaceHex)
        val onSurfaceVariant = parseHexArgb(onSurfaceVariantHex)
        val accent = parseHexArgb(accentHex)
        val onAccent = parseHexArgb(onAccentHex)
        val outline = parseHexArgb(outlineHex)

        val report = ThemeContrastReport(
            onSurfaceContrast = contrastRatio(onSurface, surface),
            onContainerContrast = contrastRatio(onSurface, container),
            onAccentContrast = contrastRatio(onAccent, accent),
            mutedTextContrast = contrastRatio(onSurfaceVariant, surface)
        )

        val failures = buildList {
            if (report.onSurfaceContrast < MIN_TEXT_CONTRAST) {
                add("text on surface (${formatRatio(report.onSurfaceContrast)} < 4.5:1)")
            }
            if (report.onContainerContrast < MIN_TEXT_CONTRAST) {
                add("text on card (${formatRatio(report.onContainerContrast)} < 4.5:1)")
            }
            if (report.onAccentContrast < MIN_TEXT_CONTRAST) {
                add("button label on accent (${formatRatio(report.onAccentContrast)} < 4.5:1)")
            }
            if (report.mutedTextContrast < MIN_MUTED_CONTRAST) {
                add("secondary text on surface (${formatRatio(report.mutedTextContrast)} < 3.5:1)")
            }
        }
        if (failures.isNotEmpty()) {
            return CustomThemeValidationResult.Invalid(
                reason = "Rejected for low contrast: ${failures.joinToString(", ")}.",
                contrast = report,
                rawJson = trimmed
            )
        }

        val resolvedId = idOverride
            ?: (fields["id"] as? String)?.takeIf { it.isNotBlank() }
            ?: "theme_${name.lowercase().replace(Regex("[^a-z0-9]+"), "_").trim('_')}_${System.currentTimeMillis()}"

        val draft = GeneratedThemeDraft(
            id = resolvedId,
            name = name.take(36),
            description = description.take(72),
            isDark = isDark,
            surfaceHex = surfaceHex.uppercase(),
            surfaceContainerHex = surfaceContainerHex.uppercase(),
            onSurfaceHex = onSurfaceHex.uppercase(),
            onSurfaceVariantHex = onSurfaceVariantHex.uppercase(),
            accentHex = accentHex.uppercase(),
            onAccentHex = onAccentHex.uppercase(),
            outlineHex = outlineHex.uppercase(),
            fontRole = fontRole,
            cornerRadiusDp = radiusDp,
            styleId = ShurStyleId.fromStorageKeyOrNull(fields["styleId"] as? String)
        )

        return CustomThemeValidationResult.Valid(
            draft = draft,
            spec = buildThemeSpec(draft),
            contrast = report
        )
    }

    /**
     * Converts a validated draft into a full [ShurThemeSpec] for live preview or app-wide use.
     */
    fun buildThemeSpec(draft: GeneratedThemeDraft): ShurThemeSpec {
        val surface = parseHexArgb(draft.surfaceHex)
        val container = parseHexArgb(draft.surfaceContainerHex)
        val onSurface = parseHexArgb(draft.onSurfaceHex)
        val onSurfaceVariant = parseHexArgb(draft.onSurfaceVariantHex)
        val accent = parseHexArgb(draft.accentHex)
        val onAccent = parseHexArgb(draft.onAccentHex)
        val outline = parseHexArgb(draft.outlineHex)

        val lowest = if (draft.isDark) blend(surface, 0xFF000000, 0.25f) else blend(surface, 0xFFFFFFFF, 0.7f)
        val low = blend(surface, container, 0.45f)
        val high = blend(container, onSurface, 0.06f)
        val highest = blend(container, onSurface, 0.12f)
        val accentContainer = blend(surface, accent, if (draft.isDark) 0.26f else 0.14f)
        val onAccentContainer = if (draft.isDark) blend(accent, 0xFFFFFFFF, 0.75f) else blend(accent, 0xFF000000, 0.5f)
        val rawAccentText = if (draft.isDark) blend(accent, 0xFFFFFFFF, 0.45f) else blend(accent, 0xFF000000, 0.15f)
        val accentText = if (contrastRatio(rawAccentText, surface) >= MIN_TEXT_CONTRAST) rawAccentText else onSurface

        val isMonoFont = draft.fontRole == ShurFontRole.SOURCE_CODE_PRO || draft.fontRole == ShurFontRole.FRAGMENT_MONO
        val isPosterFont = draft.fontRole == ShurFontRole.BARLOW_CONDENSED
        val isDotFont = draft.fontRole == ShurFontRole.DOTO

        val r = draft.cornerRadiusDp.coerceIn(MIN_CORNER_RADIUS_DP, MAX_CORNER_RADIUS_DP)
        val smallR = (r * 0.45f).toInt().coerceIn(0, 14)
        val largeR = (r + 4).coerceIn(0, 32)
        val extraLargeR = (r + 10).coerceIn(0, 36)

        return ShurThemeSpec(
            id = ShurThemeId.CUSTOM,
            displayName = draft.name,
            shortDescription = draft.description,
            palette = ShurPalette(
                accent = accent,
                onAccent = onAccent,
                accentContainer = accentContainer,
                onAccentContainer = onAccentContainer,
                accentText = accentText,
                primary = if (draft.isDark) blend(onSurface, surface, 0.15f) else blend(onSurface, surface, 0.3f),
                onPrimary = if (draft.isDark) surface else 0xFFFFFFFF,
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
                error = if (draft.isDark) 0xFFEC7C8A else 0xFF9E3F4E,
                onError = if (draft.isDark) 0xFF490013 else 0xFFFFFFFF,
                errorContainer = if (draft.isDark) 0xFF7F2737 else 0xFFFFDAD6,
                onErrorContainer = if (draft.isDark) 0xFFFFB3BC else 0xFF410002,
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
            ),
            typography = ShurTypographySpec(
                displayFont = draft.fontRole,
                bodyFont = if (isDotFont) ShurFontRole.RADIO_CANADA_BIG else draft.fontRole,
                monoFont = if (isMonoFont) draft.fontRole else ShurFontRole.SOURCE_CODE_PRO,
                headlineScale = when {
                    isPosterFont -> 1.12f
                    isDotFont -> 1.05f
                    else -> 1.0f
                },
                uppercaseHeadlines = isPosterFont,
                headlineLetterSpacingSp = when {
                    isPosterFont -> 0.2f
                    isDotFont -> 0f
                    else -> -0.3f
                }
            ),
            shapes = ShurShapeSpec(
                smallRadiusDp = smallR,
                mediumRadiusDp = r,
                largeRadiusDp = largeR,
                extraLargeRadiusDp = extraLargeR
            ),
            flags = ShurStyleFlags(
                isDark = draft.isDark,
                isRetro = isMonoFont,
                isPoster = isPosterFont,
                isDot = isDotFont,
                dotMatrixBackground = isDotFont,
                outlinedControls = isMonoFont || isDotFont,
                vinylArtwork = false,
                cassetteTimer = false,
                zeroPaddedTime = isMonoFont,
                monoSubtitles = isMonoFont,
                activeNavUsesOnSurfaceLabel = draft.isDark && !isDotFont
            )
        )
    }

    /**
     * Serializes a validated draft to compact JSON so it can be stored locally in DataStore offline.
     */
    fun serializeDraft(draft: GeneratedThemeDraft): String = buildString {
        append('{')
        append("\"id\":\"").append(escapeJson(draft.id)).append("\",")
        append("\"name\":\"").append(escapeJson(draft.name)).append("\",")
        append("\"description\":\"").append(escapeJson(draft.description)).append("\",")
        append("\"isDark\":").append(draft.isDark).append(',')
        append("\"surface\":\"").append(draft.surfaceHex).append("\",")
        append("\"surfaceContainer\":\"").append(draft.surfaceContainerHex).append("\",")
        append("\"onSurface\":\"").append(draft.onSurfaceHex).append("\",")
        append("\"onSurfaceVariant\":\"").append(draft.onSurfaceVariantHex).append("\",")
        append("\"accent\":\"").append(draft.accentHex).append("\",")
        append("\"onAccent\":\"").append(draft.onAccentHex).append("\",")
        append("\"outline\":\"").append(draft.outlineHex).append("\",")
        append("\"font\":\"").append(draft.fontRole.name).append("\",")
        append("\"cornerRadiusDp\":").append(draft.cornerRadiusDp)
        if (draft.styleId != null) {
            append(",\"styleId\":\"").append(draft.styleId.storageKey).append('"')
        }
        append('}')
    }

    /**
     * WCAG 2.1 contrast ratio between two opaque ARGB colours (1.0 .. 21.0).
     */
    fun contrastRatio(fgArgb: Long, bgArgb: Long): Double {
        val l1 = relativeLuminance(fgArgb)
        val l2 = relativeLuminance(bgArgb)
        val lighter = max(l1, l2)
        val darker = min(l1, l2)
        return (lighter + 0.05) / (darker + 0.05)
    }

    fun relativeLuminance(argb: Long): Double {
        val r = channelToLinear(((argb shr 16) and 0xFFL).toInt())
        val g = channelToLinear(((argb shr 8) and 0xFFL).toInt())
        val b = channelToLinear((argb and 0xFFL).toInt())
        return 0.2126 * r + 0.7152 * g + 0.0722 * b
    }

    private fun channelToLinear(channel: Int): Double {
        val s = channel / 255.0
        return if (s <= 0.03928) s / 12.92 else ((s + 0.055) / 1.055).pow(2.4)
    }

    private fun formatRatio(ratio: Double): String {
        val rounded = (ratio * 10.0).toInt() / 10.0
        return "${rounded}:1"
    }

    private fun validateHex(fields: Map<String, Any?>, key: String, rawJson: String): String? {
        val value = (fields[key] as? String)?.trim() ?: return null
        return if (HEX_COLOR_REGEX.matches(value)) value else null
    }

    private fun missingHexError(key: String, rawJson: String): CustomThemeValidationResult.Invalid =
        CustomThemeValidationResult.Invalid(
            reason = "Colour '$key' is missing or not a valid #RRGGBB hex code.",
            rawJson = rawJson
        )

    private fun parseHexArgb(hex: String): Long =
        (0xFFL shl 24) or hex.removePrefix("#").toLong(16)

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

    private fun escapeJson(value: String): String = buildString {
        for (ch in value) {
            when (ch) {
                '\\' -> append("\\\\")
                '"' -> append("\\\"")
                '\n' -> append("\\n")
                '\r' -> append("\\r")
                '\t' -> append("\\t")
                else -> append(ch)
            }
        }
    }

    /**
     * Minimal pure-Kotlin parser for flat JSON objects containing strings, booleans, and integers.
     * Avoids Android-only org.json dependencies so validation runs identically in JVM unit tests.
     */
    private fun parseFlatJsonObject(json: String): Map<String, Any?>? {
        val map = LinkedHashMap<String, Any?>()
        var idx = 0
        val len = json.length

        fun skipWs() {
            while (idx < len && json[idx].isWhitespace()) idx++
        }

        fun readString(): String? {
            if (idx >= len || json[idx] != '"') return null
            idx++
            val sb = StringBuilder()
            while (idx < len) {
                val ch = json[idx++]
                when (ch) {
                    '"' -> return sb.toString()
                    '\\' -> {
                        if (idx >= len) return null
                        when (val esc = json[idx++]) {
                            '"', '\\', '/' -> sb.append(esc)
                            'b' -> sb.append('\b')
                            'f' -> sb.append('\u000C')
                            'n' -> sb.append('\n')
                            'r' -> sb.append('\r')
                            't' -> sb.append('\t')
                            else -> sb.append(esc)
                        }
                    }
                    else -> sb.append(ch)
                }
            }
            return null
        }

        skipWs()
        if (idx >= len || json[idx] != '{') return null
        idx++
        skipWs()
        if (idx < len && json[idx] == '}') return map

        while (idx < len) {
            skipWs()
            val key = readString() ?: return null
            skipWs()
            if (idx >= len || json[idx] != ':') return null
            idx++
            skipWs()
            if (idx >= len) return null

            val value: Any? = when (json[idx]) {
                '"' -> readString() ?: return null
                't' -> if (json.startsWith("true", idx)) { idx += 4; true } else return null
                'f' -> if (json.startsWith("false", idx)) { idx += 5; false } else return null
                'n' -> if (json.startsWith("null", idx)) { idx += 4; null } else return null
                '-', in '0'..'9' -> {
                    val start = idx
                    if (json[idx] == '-') idx++
                    while (idx < len && (json[idx].isDigit() || json[idx] == '.')) idx++
                    val numStr = json.substring(start, idx)
                    numStr.toIntOrNull() ?: return null
                }
                else -> return null
            }

            map[key] = value
            skipWs()
            if (idx >= len) return null
            when (json[idx]) {
                ',' -> idx++
                '}' -> {
                    idx++
                    skipWs()
                    return if (idx == len) map else null
                }
                else -> return null
            }
        }
        return null
    }
}
