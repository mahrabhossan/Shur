package com.example.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.model.CustomThemeJsonEngine
import com.example.core.model.GeneratedThemeDraft
import com.example.core.model.ShurPresets
import com.example.core.model.ShurThemeId
import com.example.core.model.ShurThemeSpec
import com.example.core.model.ThemeContrastReport
import com.example.ui.ThemeGenerationUiState
import com.example.ui.ThemeUiState
import com.example.ui.components.rememberThrottledAction
import com.example.ui.theme.ShurDesign
import com.example.ui.theme.ShurTheme
import com.example.ui.theme.asShurHeadline
import java.util.Locale

@Composable
fun ThemesScreen(
    themeState: ThemeUiState,
    onSelectTheme: (ShurThemeId) -> Unit,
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
    var promptText by remember(themeState.customThemePrompt) {
        mutableStateOf(themeState.customThemePrompt)
    }
    val genState = themeState.generationState
    val isGenerating = genState is ThemeGenerationUiState.Loading

    val safeGenerate = rememberThrottledAction<String>(cooldownMs = 450L, onAction = onGenerateCustomTheme)
    val safeSavePreview = rememberThrottledAction(cooldownMs = 400L, onAction = onSavePreviewedTheme)
    val safeDiscardPreview = rememberThrottledAction(cooldownMs = 300L, onAction = onDiscardPreviewedTheme)
    val safeSelectTheme = rememberThrottledAction<ShurThemeId>(cooldownMs = 250L, onAction = onSelectTheme)
    val safeApplySaved = rememberThrottledAction<String>(cooldownMs = 250L, onAction = onSelectSavedCustomTheme)
    val safeDeleteSaved = rememberThrottledAction<String>(cooldownMs = 350L, onAction = onDeleteSavedCustomTheme)

    LazyColumn(
        modifier = modifier
            .fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 24.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(24.dp)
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
                        if (spec.flags.monoSubtitles) R.string.themes_subtitle_retro
                        else R.string.themes_subtitle_minimal
                    ),
                    style = if (spec.flags.monoSubtitles) type.monoMedium else MaterialTheme.typography.bodyMedium,
                    color = colors.onSurfaceVariant
                )
            }
        }

        // Create Custom Theme Section (Gemini via Firebase AI Logic)
        item {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = stringResource(R.string.themes_create_label),
                        style = MaterialTheme.typography.labelLarge,
                        color = colors.onSurface
                    )
                    Text(
                        text = stringResource(R.string.themes_create_helper),
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.onSurfaceVariant
                    )
                    val inputBg = if (spec.flags.isRetro) colors.surfaceContainerLowest else colors.surfaceContainerLow
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 64.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(inputBg)
                            .border(1.dp, colors.outlineVariant, RoundedCornerShape(12.dp))
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        contentAlignment = Alignment.TopStart
                    ) {
                        if (promptText.isEmpty()) {
                            Text(
                                text = stringResource(
                                    when {
                                        spec.flags.isRetro -> R.string.themes_create_hint_retro
                                        spec.flags.isPoster -> R.string.themes_create_hint_poster
                                        else -> R.string.themes_create_hint_minimal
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
                                    onClick = safeDiscardPreview,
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

        // Saved Custom Themes (Offline)
        if (themeState.savedCustomThemes.isNotEmpty()) {
            item(key = "themes_saved_header", contentType = "section_header") {
                Text(
                    text = stringResource(R.string.themes_saved_custom_section).asShurHeadline(spec),
                    style = MaterialTheme.typography.headlineMedium,
                    color = colors.onSurface
                )
            }
            items(
                items = themeState.savedCustomThemes,
                key = { it.id },
                contentType = { "saved_custom_theme" }
            ) { draft ->
                val isActive = themeState.selectedThemeId == ShurThemeId.CUSTOM &&
                    themeState.selectedSavedCustomId == draft.id
                SavedCustomThemeRow(
                    draft = draft,
                    isActive = isActive,
                    onApply = { safeApplySaved(draft.id) },
                    onDelete = { safeDeleteSaved(draft.id) }
                )
            }
        }

        // Built-in Presets Grid (Minimal, Retro, Poster, Auto)
        item(key = "themes_presets_grid", contentType = "presets_grid") {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = stringResource(R.string.themes_saved_presets).asShurHeadline(spec),
                    style = MaterialTheme.typography.headlineMedium,
                    color = colors.onSurface
                )

                val selectedId = themeState.selectedThemeId

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    ThemePresetCard(
                        title = "Minimal",
                        subtitle = "Warm Paper · Daylight",
                        isActive = selectedId == ShurThemeId.MINIMAL,
                        onClick = { safeSelectTheme(ShurThemeId.MINIMAL) },
                        swatchContent = { StandardPresetSwatch(ShurPresets.Minimal) },
                        testTag = "theme_card_minimal",
                        modifier = Modifier.weight(1f)
                    )
                    ThemePresetCard(
                        title = "Retro",
                        subtitle = "Cream & burnt orange",
                        isActive = selectedId == ShurThemeId.RETRO,
                        onClick = { safeSelectTheme(ShurThemeId.RETRO) },
                        swatchContent = { RetroCassetteSwatch(ShurPresets.Retro) },
                        testTag = "theme_card_retro",
                        modifier = Modifier.weight(1f)
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    ThemePresetCard(
                        title = "Poster",
                        subtitle = "Near-black & red",
                        isActive = selectedId == ShurThemeId.POSTER,
                        onClick = { safeSelectTheme(ShurThemeId.POSTER) },
                        swatchContent = { StandardPresetSwatch(ShurPresets.Poster) },
                        testTag = "theme_card_poster",
                        modifier = Modifier.weight(1f)
                    )
                    ThemePresetCard(
                        title = "Auto",
                        subtitle = if (themeState.isAutoDaytime) {
                            stringResource(R.string.themes_auto_status_day)
                        } else {
                            stringResource(R.string.themes_auto_status_night)
                        },
                        isActive = selectedId == ShurThemeId.AUTO,
                        onClick = { safeSelectTheme(ShurThemeId.AUTO) },
                        swatchContent = { AutoSplitSwatch() },
                        testTag = "theme_card_auto",
                        modifier = Modifier.weight(1f)
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    ThemePresetCard(
                        title = "Dot Light",
                        subtitle = "Dot matrix & red",
                        isActive = selectedId == ShurThemeId.DOT_LIGHT,
                        onClick = { safeSelectTheme(ShurThemeId.DOT_LIGHT) },
                        swatchContent = { DotPresetSwatch(ShurPresets.DotLight) },
                        testTag = "theme_card_dot_light",
                        modifier = Modifier.weight(1f)
                    )
                    ThemePresetCard(
                        title = "Dot Dark",
                        subtitle = "Black matrix & red",
                        isActive = selectedId == ShurThemeId.DOT_DARK,
                        onClick = { safeSelectTheme(ShurThemeId.DOT_DARK) },
                        swatchContent = { DotPresetSwatch(ShurPresets.DotDark) },
                        testTag = "theme_card_dot_dark",
                        modifier = Modifier.weight(1f)
                    )
                }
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
            text = stringResource(R.string.themes_preview_label),
            style = MaterialTheme.typography.labelLarge,
            color = outerColors.accentText
        )

        // Nested ShurTheme renders the exact generated colours, bundled font & corner radius live.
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

        // Contrast verification pills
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
    isActive: Boolean,
    onApply: () -> Unit,
    onDelete: () -> Unit
) {
    val colors = ShurDesign.colors
    val shapes = ShurDesign.spec.shapes
    val rowShape = RoundedCornerShape(shapes.mediumRadiusDp.dp)
    val builtSpec = remember(draft) { CustomThemeJsonEngine.buildThemeSpec(draft) }
    val fontLabel = CustomThemeJsonEngine.BUNDLED_FONT_LABELS[draft.fontRole] ?: draft.fontRole.name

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
        Box(
            modifier = Modifier
                .size(44.dp)
                .clip(RoundedCornerShape(draft.cornerRadiusDp.coerceAtMost(14).dp))
                .background(Color(builtSpec.palette.surface))
                .border(1.dp, Color(builtSpec.palette.outlineVariant), RoundedCornerShape(draft.cornerRadiusDp.coerceAtMost(14).dp)),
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
                text = "$fontLabel · ${draft.cornerRadiusDp}dp · ${if (isActive) stringResource(R.string.themes_active) else stringResource(R.string.themes_offline_ready)}",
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

@Composable
private fun ThemePresetCard(
    title: String,
    subtitle: String,
    isActive: Boolean,
    onClick: () -> Unit,
    swatchContent: @Composable () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier
) {
    val colors = ShurDesign.colors
    val shapes = ShurDesign.spec.shapes
    val cardShape = RoundedCornerShape(shapes.mediumRadiusDp.dp)
    val cardBg by animateColorAsState(
        targetValue = if (isActive) colors.surfaceContainerLowest else colors.surfaceContainerLow,
        animationSpec = tween(180),
        label = "preset_bg_$title"
    )
    val cardBorder by animateColorAsState(
        targetValue = if (isActive) colors.accent else colors.outlineVariant,
        animationSpec = tween(180),
        label = "preset_border_$title"
    )

    Column(
        modifier = modifier
            .heightIn(min = 164.dp)
            .clip(cardShape)
            .background(cardBg)
            .border(
                width = if (isActive) shapes.activeCardBorderWidthDp.dp else shapes.cardBorderWidthDp.dp,
                color = cardBorder,
                shape = cardShape
            )
            .clickable(onClick = onClick)
            .padding(14.dp)
            .testTag(testTag),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            swatchContent()
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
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
private fun StandardPresetSwatch(preset: ShurThemeSpec) {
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
private fun RetroCassetteSwatch(preset: ShurThemeSpec) {
    val swatchShape = RoundedCornerShape(6.dp)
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
                .border(2.dp, Color(preset.palette.onSurface), CircleShape)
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
                .border(2.dp, Color(preset.palette.onSurface), CircleShape)
        )
    }
}

@Composable
private fun AutoSplitSwatch() {
    val swatchShape = RoundedCornerShape(6.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(60.dp)
            .clip(swatchShape)
            .border(1.dp, ShurDesign.colors.outlineVariant, swatchShape)
    ) {
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .background(Color(ShurPresets.Minimal.palette.surface))
                .padding(8.dp),
            contentAlignment = Alignment.BottomStart
        ) {
            Box(
                modifier = Modifier
                    .size(12.dp)
                    .clip(CircleShape)
                    .background(Color(ShurPresets.Minimal.palette.accent))
            )
        }
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .background(Color(ShurPresets.Poster.palette.surface))
                .padding(8.dp),
            contentAlignment = Alignment.BottomEnd
        ) {
            Box(
                modifier = Modifier
                    .size(12.dp)
                    .clip(CircleShape)
                    .background(Color(ShurPresets.Poster.palette.accent))
            )
        }
    }
}

@Composable
private fun DotPresetSwatch(preset: ShurThemeSpec) {
    val swatchShape = RoundedCornerShape(10.dp)
    val bg = Color(preset.palette.background)
    val fg = Color(preset.palette.onSurface)
    val accent = Color(preset.palette.accent)
    val outline = Color(preset.palette.outlineVariant)
    val dotAlpha = if (preset.flags.isDark) 0.22f else 0.16f

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(60.dp)
            .clip(swatchShape)
            .background(bg)
            .border(1.dp, outline, swatchShape)
    ) {
        androidx.compose.foundation.Canvas(modifier = Modifier.fillMaxSize()) {
            val step = 8.dp.toPx()
            val radius = 0.9.dp.toPx()
            val dotColor = fg.copy(alpha = dotAlpha)
            var y = step / 2f
            while (y < size.height) {
                var x = step / 2f
                while (x < size.width) {
                    drawCircle(
                        color = dotColor,
                        radius = radius,
                        center = androidx.compose.ui.geometry.Offset(x, y)
                    )
                    x += step
                }
                y += step
            }
        }
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 10.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Aa",
                fontFamily = com.example.ui.theme.DotoFamily,
                fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
                color = fg,
                fontSize = androidx.compose.ui.unit.TextUnit(20f, androidx.compose.ui.unit.TextUnitType.Sp)
            )
            Box(
                modifier = Modifier
                    .size(18.dp)
                    .clip(CircleShape)
                    .background(accent)
            )
        }
    }
}

