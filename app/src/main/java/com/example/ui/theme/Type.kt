package com.example.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.core.model.ShurFontRole
import com.example.core.model.ShurTypographySpec

val WixMadeforDisplayFamily = FontFamily(
    Font(R.font.wix_madefor_display, FontWeight.Normal),
    Font(R.font.wix_madefor_display, FontWeight.SemiBold),
    Font(R.font.wix_madefor_display, FontWeight.Bold)
)

val RadioCanadaBigFamily = FontFamily(
    Font(R.font.radio_canada_big, FontWeight.Normal),
    Font(R.font.radio_canada_big, FontWeight.Medium),
    Font(R.font.radio_canada_big, FontWeight.SemiBold),
    Font(R.font.radio_canada_big, FontWeight.Bold)
)

val SourceCodeProFamily = FontFamily(
    Font(R.font.source_code_pro, FontWeight.Normal),
    Font(R.font.source_code_pro, FontWeight.Medium),
    Font(R.font.source_code_pro, FontWeight.SemiBold)
)

val BarlowCondensedFamily = FontFamily(
    Font(R.font.barlow_condensed, FontWeight.Normal),
    Font(R.font.barlow_condensed, FontWeight.SemiBold),
    Font(R.font.barlow_condensed, FontWeight.Bold)
)

val CommissionerFamily = FontFamily(
    Font(R.font.commissioner, FontWeight.Normal),
    Font(R.font.commissioner, FontWeight.Medium),
    Font(R.font.commissioner, FontWeight.SemiBold)
)

val FragmentMonoFamily = FontFamily(
    Font(R.font.fragment_mono, FontWeight.Normal),
    Font(R.font.fragment_mono, FontWeight.Medium),
    Font(R.font.fragment_mono, FontWeight.SemiBold)
)

val DotoFamily = FontFamily(
    Font(R.font.doto, FontWeight.Normal),
    Font(R.font.doto, FontWeight.Medium),
    Font(R.font.doto, FontWeight.SemiBold),
    Font(R.font.doto, FontWeight.Bold)
)

val NotoSansBengaliFamily = FontFamily(
    Font(R.font.noto_sans_bengali, FontWeight.Normal),
    Font(R.font.noto_sans_bengali, FontWeight.Medium),
    Font(R.font.noto_sans_bengali, FontWeight.SemiBold),
    Font(R.font.noto_sans_bengali, FontWeight.Bold)
)

fun ShurFontRole.toFontFamily(): FontFamily = when (this) {
    ShurFontRole.WIX_MADEFOR_DISPLAY -> WixMadeforDisplayFamily
    ShurFontRole.RADIO_CANADA_BIG -> RadioCanadaBigFamily
    ShurFontRole.SOURCE_CODE_PRO -> SourceCodeProFamily
    ShurFontRole.BARLOW_CONDENSED -> BarlowCondensedFamily
    ShurFontRole.COMMISSIONER -> CommissionerFamily
    ShurFontRole.FRAGMENT_MONO -> FragmentMonoFamily
    ShurFontRole.DOTO -> DotoFamily
}

/**
 * Returns true if the string contains any Bengali Unicode character (\u0980..\u09FF).
 */
fun String.containsBangla(): Boolean = any { it in '\u0980'..'\u09FF' }

/**
 * Applies bundled Noto Sans Bengali whenever text contains Bangla characters so headings
 * using Doto (Latin/digits only) and body copy both render cleanly and legibly.
 */
fun TextStyle.forText(text: String): TextStyle =
    if (text.containsBangla()) copy(fontFamily = NotoSansBengaliFamily) else this

data class ShurTypeTokens(
    val displayFamily: FontFamily,
    val bodyFamily: FontFamily,
    val monoFamily: FontFamily,
    val monoLarge: TextStyle,
    val monoMedium: TextStyle,
    val typography: Typography
)

fun ShurTypographySpec.toComposeTypeTokens(): ShurTypeTokens {
    val display = displayFont.toFontFamily()
    val body = bodyFont.toFontFamily()
    val mono = monoFont.toFontFamily()
    val hScale = headlineScale

    val m3Typography = Typography(
        displayLarge = TextStyle(
            fontFamily = display,
            fontWeight = FontWeight.Bold,
            fontSize = (32f * hScale).sp,
            lineHeight = (36f * hScale).sp,
            letterSpacing = headlineLetterSpacingSp.sp
        ),
        headlineLarge = TextStyle(
            fontFamily = display,
            fontWeight = FontWeight.Bold,
            fontSize = (28f * hScale).sp,
            lineHeight = (33f * hScale).sp,
            letterSpacing = headlineLetterSpacingSp.sp
        ),
        headlineMedium = TextStyle(
            fontFamily = display,
            fontWeight = if (hScale > 1.05f) FontWeight.Bold else FontWeight.SemiBold,
            fontSize = (22f * hScale).sp,
            lineHeight = (27f * hScale).sp,
            letterSpacing = (-0.2).sp
        ),
        titleLarge = TextStyle(
            fontFamily = body,
            fontWeight = FontWeight.SemiBold,
            fontSize = 18.sp,
            lineHeight = 24.sp
        ),
        titleMedium = TextStyle(
            fontFamily = body,
            fontWeight = FontWeight.SemiBold,
            fontSize = 16.sp,
            lineHeight = 22.sp
        ),
        bodyLarge = TextStyle(
            fontFamily = body,
            fontWeight = FontWeight.Normal,
            fontSize = 16.sp,
            lineHeight = 24.sp
        ),
        bodyMedium = TextStyle(
            fontFamily = body,
            fontWeight = FontWeight.Normal,
            fontSize = 14.sp,
            lineHeight = 20.sp,
            letterSpacing = 0.1.sp
        ),
        labelLarge = TextStyle(
            fontFamily = body,
            fontWeight = FontWeight.SemiBold,
            fontSize = 14.sp,
            lineHeight = 20.sp,
            letterSpacing = 0.1.sp
        ),
        labelMedium = TextStyle(
            fontFamily = body,
            fontWeight = FontWeight.Medium,
            fontSize = 12.sp,
            lineHeight = 16.sp,
            letterSpacing = 0.2.sp
        ),
        labelSmall = TextStyle(
            fontFamily = body,
            fontWeight = FontWeight.Medium,
            fontSize = 12.sp,
            lineHeight = 14.sp,
            letterSpacing = 0.2.sp
        )
    )

    return ShurTypeTokens(
        displayFamily = display,
        bodyFamily = body,
        monoFamily = mono,
        monoLarge = TextStyle(
            fontFamily = mono,
            fontWeight = FontWeight.SemiBold,
            fontSize = 32.sp,
            lineHeight = 38.sp,
            letterSpacing = (-0.5).sp,
            fontFeatureSettings = "tnum"
        ),
        monoMedium = TextStyle(
            fontFamily = mono,
            fontWeight = FontWeight.Medium,
            fontSize = 13.sp,
            lineHeight = 18.sp,
            fontFeatureSettings = "tnum"
        ),
        typography = m3Typography
    )
}
