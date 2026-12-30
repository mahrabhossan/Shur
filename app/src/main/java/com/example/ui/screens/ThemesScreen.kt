package com.example.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.core.model.CustomThemeJsonEngine
import com.example.core.model.GeneratedThemeDraft
import com.example.core.model.ShurColorPresetSpec
import com.example.core.model.ShurPresets
import com.example.core.model.ShurStyleId
import com.example.core.model.ShurThemeId
import com.example.core.model.ThemeContrastReport
import com.example.ui.ThemeGenerationUiState
import com.example.ui.ThemeUiState
import com.example.ui.components.rememberThrottledAction
import com.example.ui.theme.BarlowCondensedFamily
import com.example.ui.theme.DotoFamily
import com.example.ui.theme.ShurDesign
import com.example.ui.theme.ShurTheme
import com.example.ui.theme.WixMadeforDisplayFamily
import com.example.ui.theme.asShurHeadline
import java.util.Locale

@Composable
fun ThemesScreen(
    themeState: ThemeUiState,
    onSelectStyle: (ShurStyleId) -> Unit,
    onSelectPreset: (String) -> Unit,
    onGenerateCustomTheme: (String) -> Unit,
    onSavePreviewedTheme: () -> Unit,
    onDiscardPreviewedTheme: () -> Unit,
    onSelectSavedCustomTheme: (String) -> Unit,
    onDeleteSavedCustomTheme: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = ShurDesign.colors
    val spec = ShurDesign.spec
    val type = ShurDesign.type
    val selectedStyle = themeState.selectedStyleId
    val isCustomActive = themeState.selectedThemeId == ShurThemeId.CUSTOM &&
        themeState.selectedSavedCustomId != null

    var promptText by remember(themeState.customThemePrompt) {
        mutableStateOf(themeState.customThemePrompt)
    }
    val genState = themeState.generationState
    val isGenerating = genState is ThemeGenerationUiState.Loading

    val safeGenerate = rememberThrottledAction<String>(cooldownMs = 450L, onAction = onGenerateCustomTheme)
    val safeSavePreview = rememberThrottledAction(cooldownMs = 400L, onAction = onSavePreviewedTheme)
    val safeDiscardPreview = rememberThrottledAction(cooldownMs = 300L, onAction = onDiscardPreviewedTheme)
    val safeSelectStyle = rememberThrottledAction<ShurStyleId>(cooldownMs = 200L, onAction = onSelectStyle)
    val safeSelectPreset = rememberThrottledAction<String>(cooldownMs = 180L, onAction = onSelectPreset)
    val safeApplySaved = rememberThrottledAction<String>(cooldownMs = 220L, onAction = onSelectSavedCustomTheme)
    val safeDeleteSaved = rememberThrottledAction<String>(cooldownMs = 350L, onAction = onDeleteSavedCustomTheme)

    val styleCustomThemes = themeState.customThemesForSelectedStyle

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 24.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(22.dp)
    ) {
        // Header
        item(key = "themes_header", contentType = "header") {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = stringResource(R.string.themes_title).asShurHeadline(spec),
                    style = MaterialTheme.typography.headlineLarge,
                    color = colors.onSurface
                )
                Text(
                    text = stringResource(
                        if (selectedStyle == ShurStyleId.RETRO_VINYL) R.string.themes_subtitle_retro
                        else R.string.themes_subtitle_minimal
                    ),
                    style = if (spec.flags.monoSubtitles) type.monoMedium else MaterialTheme.typography.bodyMedium,
                    color = colors.onSurfaceVariant
                )
            }
        }

        // Create a theme (Gemini via Firebase AI Logic) — saved under selected style
        item(key = "themes_create_card", contentType = "create_theme") {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = stringResource(R.string.themes_create_label),
                            style = MaterialTheme.typography.labelLarge,
                            color = colors.onSurface
                        )
                        Text(
                            text = stringResource(R.string.themes_style_saved_under, selectedStyle.displayName),
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.onSurfaceVariant
                        )
                    }
                    val inputBg = when {
                        spec.flags.isDot -> colors.surfaceContainerLowest
                        spec.flags.isRetro -> colors.surfaceContainerLowest
                        else -> colors.surfaceContainerLow
                    }
                    val inputShape = if (spec.flags.isDot) CircleShape else RoundedCornerShape(12.dp)
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 54.dp)
                            .clip(inputShape)
                            .background(inputBg)
                            .border(1.dp, colors.outlineVariant, inputShape)
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        contentAlignment = Alignment.CenterStart
                    ) {
                        if (promptText.isEmpty()) {
                            Text(
                                text = stringResource(
                                    when (selectedStyle) {
                                        ShurStyleId.DOT_MATRIX -> R.string.themes_create_hint_dot
                                        ShurStyleId.BOLD_POSTER -> R.string.themes_create_hint_poster
                                        ShurStyleId.RETRO_VINYL -> R.string.themes_create_hint_retro
                                        ShurStyleId.WARM_PAPER -> R.string.themes_create_hint_minimal
                                    }
                                ),
                                style = MaterialTheme.typography.bodyLarge,
                                color = colors.onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        BasicTextField(
                            value = promptText,
                            onValueChange = { promptText = it },
                            maxLines = 3,
                            enabled = !isGenerating,
                            textStyle = MaterialTheme.typography.bodyLarge.copy(color = colors.onSurface),
                            cursorBrush = SolidColor(colors.accent),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("theme_prompt_input")
                        )
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .clip(CircleShape)
                        .background(if (isGenerating) colors.surfaceContainer else colors.accent)
                        .clickable(enabled = !isGenerating) {
                            safeGenerate(promptText)
                        }
                        .padding(horizontal = 24.dp)
                        .testTag("apply_custom_theme_button"),
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (isGenerating) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = colors.accent
                        )
                        Text(
                            text = stringResource(R.string.themes_generating),
                            style = MaterialTheme.typography.labelLarge,
                            color = colors.onSurface
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Filled.AutoAwesome,
                            contentDescription = null,
                            tint = colors.onAccent,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = stringResource(R.string.themes_generate_gemini),
                            style = MaterialTheme.typography.labelLarge,
                            color = colors.onAccent
                        )
                    }
                }
            }
        }

        // Animated Error / Live Preview Card before saving
        if (genState !is ThemeGenerationUiState.Idle && genState !is ThemeGenerationUiState.Loading) {
            item(key = "theme_generation_feedback", contentType = "theme_feedback") {
                AnimatedContent(
                    targetState = genState,
                    transitionSpec = {
                        (fadeIn(tween(180)) + expandVertically(tween(180))) togetherWith
                            (fadeOut(tween(140)) + shrinkVertically(tween(140)))
                    },
                    label = "theme_gen_feedback_transition"
                ) { state ->
                    when (state) {
                        is ThemeGenerationUiState.Error -> {
                            ThemeGenerationErrorCard(
                                state = state,
                                onDismiss = safeDiscardPreview
                            )
                        }

                        is ThemeGenerationUiState.Preview -> {
                            ThemePreviewBeforeSaveCard(
                                preview = state,
                                onSave = safeSavePreview,
                                onDiscard = safeDiscardPreview
                            )
                        }

                        else -> Spacer(Modifier.height(0.dp))
                    }
                }
            }
        }

        // Level 1: Main Styles (Dot Matrix, Bold Poster, Retro Vinyl, Warm Paper)
        item(key = "themes_level1_styles", contentType = "styles_grid") {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = stringResource(R.string.themes_styles_section).asShurHeadline(spec),
                    style = MaterialTheme.typography.headlineMedium,
                    color = colors.onSurface
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    StyleChoiceCard(
                        styleId = ShurStyleId.DOT_MATRIX,
                        isSelected = selectedStyle == ShurStyleId.DOT_MATRIX,
                        onClick = { safeSelectStyle(ShurStyleId.DOT_MATRIX) },
                        modifier = Modifier.weight(1f)
                    )
                    StyleChoiceCard(
                        styleId = ShurStyleId.BOLD_POSTER,
                        isSelected = selectedStyle == ShurStyleId.BOLD_POSTER,
                        onClick = { safeSelectStyle(ShurStyleId.BOLD_POSTER) },
                        modifier = Modifier.weight(1f)
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    StyleChoiceCard(
                        styleId = ShurStyleId.RETRO_VINYL,
                        isSelected = selectedStyle == ShurStyleId.RETRO_VINYL,
                        onClick = { safeSelectStyle(ShurStyleId.RETRO_VINYL) },
                        modifier = Modifier.weight(1f)
                    )
                    StyleChoiceCard(
                        styleId = ShurStyleId.WARM_PAPER,
                        isSelected = selectedStyle == ShurStyleId.WARM_PAPER,
                        onClick = { safeSelectStyle(ShurStyleId.WARM_PAPER) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // Level 2: Four Presets directly below for the selected style
        item(key = "themes_level2_presets", contentType = "presets_grid") {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = stringResource(R.string.themes_saved_presets).asShurHeadline(spec),
                    style = MaterialTheme.typography.headlineMedium,
                    color = colors.onSurface
                )

                AnimatedContent(
                    targetState = selectedStyle to themeState.availablePresets,
                    transitionSpec = {
                        fadeIn(tween(180)) togetherWith fadeOut(tween(120))
                    },
                    label = "style_presets_swap"
                ) { (styleId, presets) ->
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        val rows = presets.chunked(2)
                        rows.forEach { rowPresets ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                rowPresets.forEach { preset ->
                                    val isPresetActive = !isCustomActive &&
                                        themeState.selectedPresetId == preset.id
                                    ThemePresetCard(
                                        preset = preset,
                                        styleId = styleId,
                                        isActive = isPresetActive,
                                        onClick = { safeSelectPreset(preset.id) },
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                                if (rowPresets.size == 1) {
                                    Spacer(modifier = Modifier.weight(1f))
                                }
                            }
                        }
                    }
                }
            }
        }

        // Saved Custom Themes under the currently selected style
        if (styleCustomThemes.isNotEmpty()) {
            item(key = "themes_saved_header", contentType = "section_header") {
                Text(
                    text = stringResource(R.string.themes_saved_custom_section).asShurHeadline(spec),
                    style = MaterialTheme.typography.headlineMedium,
                    color = colors.onSurface
                )
            }
            items(
                items = styleCustomThemes,
                key = { it.id },
                contentType = { "saved_custom_theme" }
            ) { draft ->
                val isActive = isCustomActive && themeState.selectedSavedCustomId == draft.id
                SavedCustomThemeRow(
                    draft = draft,
                    fallbackStyle = selectedStyle,
                    isActive = isActive,
                    onApply = { safeApplySaved(draft.id) },
                    onDelete = { safeDeleteSaved(draft.id) }
                )
            }
        }
    }
}

@Composable
private fun StyleChoiceCard(
    styleId: ShurStyleId,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = ShurDesign.colors
    val shapes = ShurDesign.spec.shapes
    val cardShape = RoundedCornerShape(shapes.mediumRadiusDp.dp)
    val bg by animateColorAsState(
        targetValue = if (isSelected) colors.surfaceContainerLowest else colors.surfaceContainerLow,
        animationSpec = tween(180),
        label = "style_bg_${styleId.storageKey}"
    )
    val borderColor by animateColorAsState(
        targetValue = if (isSelected) colors.accent else colors.outlineVariant,
        animationSpec = tween(180),
        label = "style_border_${styleId.storageKey}"
    )

    Row(
        modifier = modifier
            .heightIn(min = 64.dp)
            .clip(cardShape)
            .background(bg)
            .border(
                width = if (isSelected) shapes.activeCardBorderWidthDp.dp else 1.dp,
                color = borderColor,
                shape = cardShape
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp)
            .testTag("style_card_${styleId.storageKey}"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        StyleMiniBadge(styleId = styleId)
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = styleId.displayName,
                style = MaterialTheme.typography.titleSmall,
                color = colors.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = if (isSelected) stringResource(R.string.themes_selected) else styleId.shortTag,
                style = MaterialTheme.typography.labelSmall,
                color = if (isSelected) colors.accentText else colors.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun StyleMiniBadge(styleId: ShurStyleId) {
    val badgeShape = when (styleId) {
        ShurStyleId.DOT_MATRIX -> RoundedCornerShape(10.dp)
        ShurStyleId.BOLD_POSTER -> RoundedCornerShape(6.dp)
        ShurStyleId.RETRO_VINYL -> RoundedCornerShape(8.dp)
        ShurStyleId.WARM_PAPER -> RoundedCornerShape(8.dp)
    }
    when (styleId) {
        ShurStyleId.DOT_MATRIX -> {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(badgeShape)
                    .background(Color(ShurPresets.DotLight.palette.surface))
                    .border(1.dp, Color(ShurPresets.DotLight.palette.outlineVariant), badgeShape),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val step = 6.dp.toPx()
                    val r = 0.7.dp.toPx()
                    val dot = Color(0xFF111111).copy(alpha = 0.16f)
                    var y = step / 2f
                    while (y < size.height) {
                        var x = step / 2f
                        while (x < size.width) {
                            drawCircle(color = dot, radius = r, center = Offset(x, y))
                            x += step
                        }
                        y += step
                    }
                }
                Text(
                    text = "Aa",
                    fontFamily = DotoFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp,
                    color = Color(0xFF111111)
                )
            }
        }

        ShurStyleId.BOLD_POSTER -> {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(badgeShape)
                    .background(Color(ShurPresets.Poster.palette.surface))
                    .border(1.dp, Color(ShurPresets.Poster.palette.outlineVariant), badgeShape),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "AA",
                    fontFamily = BarlowCondensedFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 17.sp,
                    color = Color(ShurPresets.Poster.palette.accent)
                )
            }
        }

        ShurStyleId.RETRO_VINYL -> {
            Row(
                modifier = Modifier
                    .size(38.dp)
                    .clip(badgeShape)
                    .background(Color(ShurPresets.Retro.palette.surface))
                    .border(1.dp, Color(ShurPresets.Retro.palette.outlineVariant), badgeShape)
                    .padding(horizontal = 5.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .border(1.5.dp, Color(ShurPresets.Retro.palette.onSurface), CircleShape)
                )
                Box(
                    modifier = Modifier
                        .width(8.dp)
                        .height(3.dp)
                        .clip(CircleShape)
                        .background(Color(ShurPresets.Retro.palette.accent))
                )
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .border(1.5.dp, Color(ShurPresets.Retro.palette.onSurface), CircleShape)
                )
            }
        }

        ShurStyleId.WARM_PAPER -> {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(badgeShape)
                    .background(Color(ShurPresets.Minimal.palette.surface))
                    .border(1.dp, Color(ShurPresets.Minimal.palette.outlineVariant), badgeShape),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "Aa",
                    fontFamily = WixMadeforDisplayFamily,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 15.sp,
                    color = Color(ShurPresets.Minimal.palette.accent)
                )
            }
        }
    }
}

@Composable
private fun ThemePresetCard(
    preset: ShurColorPresetSpec,
    styleId: ShurStyleId,
    isActive: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = ShurDesign.colors
    val shapes = ShurDesign.spec.shapes
    val cardShape = RoundedCornerShape(shapes.mediumRadiusDp.dp)
    val cardBg by animateColorAsState(
        targetValue = if (isActive) colors.surfaceContainerLowest else colors.surfaceContainerLow,
        animationSpec = tween(180),
        label = "preset_bg_${preset.id}"
    )
    val cardBorder by animateColorAsState(
        targetValue = if (isActive) colors.accent else colors.outlineVariant,
        animationSpec = tween(180),
        label = "preset_border_${preset.id}"
    )

    Column(
        modifier = modifier
            .heightIn(min = 166.dp)
            .clip(cardShape)
            .background(cardBg)
            .border(
                width = if (isActive) shapes.activeCardBorderWidthDp.dp else shapes.cardBorderWidthDp.dp,
                color = cardBorder,
                shape = cardShape
            )
            .clickable(onClick = onClick)
            .padding(14.dp)
            .testTag("preset_card_${preset.id}"),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            when {
                styleId == ShurStyleId.RETRO_VINYL -> RetroCassettePresetSwatch(preset)
                styleId == ShurStyleId.DOT_MATRIX && preset.id == "dot_matrix" -> DotGridPresetSwatch(preset)
                else -> StandardPillDotSwatch(preset)
            }
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = preset.displayName,
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = preset.shortDescription,
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        Spacer(Modifier.height(8.dp))

        Text(
            text = stringResource(if (isActive) R.string.themes_active else R.string.themes_tap_apply),
            style = MaterialTheme.typography.labelMedium,
            color = if (isActive) colors.accentText else colors.onSurfaceVariant
        )
    }
}

@Composable
private fun StandardPillDotSwatch(preset: ShurColorPresetSpec) {
    val swatchShape = RoundedCornerShape(6.dp)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(60.dp)
            .clip(swatchShape)
            .background(Color(preset.palette.surface))
            .border(1.dp, Color(preset.palette.outlineVariant), swatchShape)
            .padding(10.dp),
        contentAlignment = Alignment.BottomStart
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Bottom
        ) {
            Box(
                modifier = Modifier
                    .width(26.dp)
                    .height(8.dp)
                    .clip(CircleShape)
                    .background(Color(preset.palette.onSurface))
            )
            Box(
                modifier = Modifier
                    .size(16.dp)
                    .clip(CircleShape)
                    .background(Color(preset.palette.accent))
            )
        }
    }
}

@Composable
private fun DotGridPresetSwatch(preset: ShurColorPresetSpec) {
    val swatchShape = RoundedCornerShape(6.dp)
    val bg = Color(preset.palette.surface)
    val fg = Color(preset.palette.onSurface)
    val accent = Color(preset.palette.accent)
    val outline = Color(preset.palette.outlineVariant)
    val dotAlpha = if (preset.isDark) 0.22f else 0.14f

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(60.dp)
            .clip(swatchShape)
            .background(bg)
            .border(1.dp, outline, swatchShape)
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val step = 8.dp.toPx()
            val radius = 0.85.dp.toPx()
            val dotColor = fg.copy(alpha = dotAlpha)
            var y = step / 2f
            while (y < size.height) {
                var x = step / 2f
                while (x < size.width) {
                    drawCircle(
                        color = dotColor,
                        radius = radius,
                        center = Offset(x, y)
                    )
                    x += step
                }
                y += step
            }
        }
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Bottom
        ) {
            Box(
                modifier = Modifier
                    .width(26.dp)
                    .height(8.dp)
                    .clip(CircleShape)
                    .background(fg)
            )
            Box(
                modifier = Modifier
                    .size(16.dp)
                    .clip(CircleShape)
                    .background(accent)
            )
        }
    }
}

@Composable
private fun RetroCassettePresetSwatch(preset: ShurColorPresetSpec) {
    val swatchShape = RoundedCornerShape(6.dp)
    val reelColor = if (preset.id == "retro_chrome_c60") {
        Color(preset.palette.accent)
    } else {
        Color(preset.palette.onSurface)
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(60.dp)
            .clip(swatchShape)
            .background(Color(preset.palette.surface))
            .border(1.dp, Color(preset.palette.outlineVariant), swatchShape)
            .padding(horizontal = 12.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(16.dp)
                .border(1.8.dp, reelColor, CircleShape)
        )
        Box(
            modifier = Modifier
                .width(30.dp)
                .height(8.dp)
                .clip(CircleShape)
                .background(Color(preset.palette.accent))
        )
        Box(
            modifier = Modifier
                .size(16.dp)
                .border(1.8.dp, reelColor, CircleShape)
        )
    }
}

@Composable
private fun ThemeGenerationErrorCard(
    state: ThemeGenerationUiState.Error,
    onDismiss: () -> Unit
) {
    val colors = ShurDesign.colors
    val spec = ShurDesign.spec
    val type = ShurDesign.type
    var showRaw by remember(state.rawJson) { mutableStateOf(false) }
    val cardShape = RoundedCornerShape(spec.shapes.mediumRadiusDp.dp)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(cardShape)
            .background(colors.errorContainer)
            .border(1.dp, colors.error, cardShape)
            .padding(14.dp)
            .testTag("theme_generation_error_card"),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = Icons.Filled.ErrorOutline,
                contentDescription = null,
                tint = colors.onErrorContainer,
                modifier = Modifier.size(20.dp)
            )
            Text(
                text = stringResource(R.string.themes_rejected_title),
                style = MaterialTheme.typography.titleSmall,
                color = colors.onErrorContainer,
                modifier = Modifier.weight(1f)
            )
            IconButton(
                onClick = onDismiss,
                modifier = Modifier.testTag("theme_dismiss_error_button")
            ) {
                Icon(
                    imageVector = Icons.Filled.Close,
                    contentDescription = stringResource(R.string.themes_discard),
                    tint = colors.onErrorContainer
                )
            }
        }
        Text(
            text = state.message,
            style = MaterialTheme.typography.bodySmall,
            color = colors.onErrorContainer
        )
        if (state.rawJson.isNotBlank()) {
            Text(
                text = stringResource(
                    if (showRaw) R.string.themes_hide_json else R.string.themes_show_json
                ),
                style = MaterialTheme.typography.labelSmall,
                color = colors.onErrorContainer,
                modifier = Modifier
                    .heightIn(min = 36.dp)
                    .clickable { showRaw = !showRaw }
                    .padding(vertical = 6.dp)
            )
            if (showRaw) {
                Text(
                    text = state.rawJson,
                    style = type.monoMedium,
                    color = colors.onErrorContainer
                )
            }
        }
    }
}

@Composable
private fun ThemePreviewBeforeSaveCard(
    preview: ThemeGenerationUiState.Preview,
    onSave: () -> Unit,
    onDiscard: () -> Unit
) {
    val outerColors = ShurDesign.colors
    val outerSpec = ShurDesign.spec
    val outerShape = RoundedCornerShape(outerSpec.shapes.mediumRadiusDp.dp)
    var showJson by remember(preview.rawJson) { mutableStateOf(false) }
    val fontLabel = CustomThemeJsonEngine.BUNDLED_FONT_LABELS[preview.draft.fontRole] ?: preview.draft.fontRole.name
    val styleLabel = preview.draft.styleId?.displayName ?: ShurStyleId.WARM_PAPER.displayName

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(outerShape)
            .background(outerColors.surfaceContainerLow)
            .border(2.dp, outerColors.accent, outerShape)
            .padding(14.dp)
            .testTag("theme_preview_card"),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = "${stringResource(R.string.themes_preview_label)} · $styleLabel",
            style = MaterialTheme.typography.labelLarge,
            color = outerColors.accentText
        )

        ShurTheme(spec = preview.spec) {
            val pc = ShurDesign.colors
            val ps = ShurDesign.spec
            val cardR = RoundedCornerShape(ps.shapes.mediumRadiusDp.dp)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(cardR)
                    .background(pc.surface)
                    .border(1.dp, pc.outlineVariant, cardR)
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = preview.draft.name.asShurHeadline(ps),
                    style = MaterialTheme.typography.headlineMedium,
                    color = pc.onSurface
                )
                Text(
                    text = preview.draft.description,
                    style = MaterialTheme.typography.bodyMedium,
                    color = pc.onSurfaceVariant
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(cardR)
                        .background(pc.surfaceContainer)
                        .border(1.dp, pc.outlineVariant, cardR)
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = "Midnight Rain",
                            style = MaterialTheme.typography.titleMedium,
                            color = pc.onSurface
                        )
                        Text(
                            text = "$fontLabel · ${preview.draft.cornerRadiusDp}dp",
                            style = MaterialTheme.typography.labelSmall,
                            color = pc.onSurfaceVariant
                        )
                    }
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(pc.accent),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.PlayArrow,
                            contentDescription = null,
                            tint = pc.onAccent,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }

        ContrastSummaryRow(contrast = preview.contrast)

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .clip(CircleShape)
                    .background(outerColors.accent)
                    .clickable(onClick = onSave)
                    .padding(horizontal = 12.dp)
                    .testTag("theme_save_preview_button"),
                horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Filled.Check,
                    contentDescription = null,
                    tint = outerColors.onAccent,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = stringResource(R.string.themes_save_apply),
                    style = MaterialTheme.typography.labelLarge,
                    color = outerColors.onAccent
                )
            }
            Row(
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .clip(CircleShape)
                    .background(outerColors.surfaceContainer)
                    .border(1.dp, outerColors.outlineVariant, CircleShape)
                    .clickable(onClick = onDiscard)
                    .padding(horizontal = 16.dp)
                    .testTag("theme_discard_preview_button"),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.themes_discard),
                    style = MaterialTheme.typography.labelLarge,
                    color = outerColors.onSurface
                )
            }
        }

        Text(
            text = stringResource(if (showJson) R.string.themes_hide_json else R.string.themes_show_json),
            style = MaterialTheme.typography.labelSmall,
            color = outerColors.onSurfaceVariant,
            modifier = Modifier
                .clickable { showJson = !showJson }
                .padding(vertical = 4.dp)
        )
        if (showJson) {
            Text(
                text = preview.rawJson,
                style = ShurDesign.type.monoMedium,
                color = outerColors.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun ContrastSummaryRow(contrast: ThemeContrastReport) {
    val colors = ShurDesign.colors
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(
            text = String.format(Locale.US, "Text %.1f:1", contrast.onSurfaceContrast),
            style = MaterialTheme.typography.labelSmall,
            color = colors.onSurfaceVariant,
            modifier = Modifier.weight(1f)
        )
        Text(
            text = String.format(Locale.US, "Card %.1f:1", contrast.onContainerContrast),
            style = MaterialTheme.typography.labelSmall,
            color = colors.onSurfaceVariant,
            modifier = Modifier.weight(1f)
        )
        Text(
            text = String.format(Locale.US, "Button %.1f:1", contrast.onAccentContrast),
            style = MaterialTheme.typography.labelSmall,
            color = colors.onSurfaceVariant,
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun SavedCustomThemeRow(
    draft: GeneratedThemeDraft,
    fallbackStyle: ShurStyleId,
    isActive: Boolean,
    onApply: () -> Unit,
    onDelete: () -> Unit
) {
    val colors = ShurDesign.colors
    val shapes = ShurDesign.spec.shapes
    val rowShape = RoundedCornerShape(shapes.mediumRadiusDp.dp)
    val styleId = draft.styleId ?: fallbackStyle
    val builtSpec = remember(draft, styleId) {
        ShurPresets.applyStyleToCustomTheme(CustomThemeJsonEngine.buildThemeSpec(draft), styleId)
    }

    val rowBg by animateColorAsState(
        targetValue = if (isActive) colors.surfaceContainerLowest else colors.surfaceContainerLow,
        animationSpec = tween(180),
        label = "saved_theme_bg"
    )
    val rowBorder by animateColorAsState(
        targetValue = if (isActive) colors.accent else colors.outlineVariant,
        animationSpec = tween(180),
        label = "saved_theme_border"
    )

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(rowShape)
            .background(rowBg)
            .border(
                width = if (isActive) shapes.activeCardBorderWidthDp.dp else 1.dp,
                color = rowBorder,
                shape = rowShape
            )
            .clickable(onClick = onApply)
            .padding(start = 12.dp, end = 4.dp, top = 10.dp, bottom = 10.dp)
            .testTag("saved_custom_theme_${draft.id}"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        val swatchShape = RoundedCornerShape(draft.cornerRadiusDp.coerceAtMost(14).dp)
        Box(
            modifier = Modifier
                .size(44.dp)
                .clip(swatchShape)
                .background(Color(builtSpec.palette.surface))
                .border(1.dp, Color(builtSpec.palette.outlineVariant), swatchShape),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .size(16.dp)
                    .clip(CircleShape)
                    .background(Color(builtSpec.palette.accent))
            )
        }
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = draft.name,
                style = MaterialTheme.typography.titleMedium,
                color = colors.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = "${styleId.displayName} · ${if (isActive) stringResource(R.string.themes_active) else stringResource(R.string.themes_offline_ready)}",
                style = MaterialTheme.typography.labelSmall,
                color = if (isActive) colors.accentText else colors.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        IconButton(
            onClick = onDelete,
            modifier = Modifier.testTag("delete_custom_theme_${draft.id}")
        ) {
            Icon(
                imageVector = Icons.Filled.Delete,
                contentDescription = stringResource(R.string.themes_delete_saved_desc),
                tint = colors.onSurfaceVariant
            )
        }
    }
}
