package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.core.model.CustomThemeJsonEngine
import com.example.core.model.CustomThemeValidationResult
import com.example.core.model.GeneratedThemeDraft
import com.example.core.model.ShurPresets
import com.example.core.model.ShurStyleId
import com.example.core.model.ShurThemeId
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

private val Context.shurThemeDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "shur_theme_preferences"
)

data class SavedThemePreferences(
    val selectedStyleId: ShurStyleId = ShurStyleId.WARM_PAPER,
    val selectedPresetId: String = ShurPresets.defaultPresetIdForStyle(ShurStyleId.WARM_PAPER),
    val selectedThemeId: ShurThemeId = ShurThemeId.MINIMAL,
    val selectedSavedCustomId: String? = null,
    val savedCustomThemes: List<GeneratedThemeDraft> = emptyList(),
    val customThemePrompt: String = "",
    val calmQueueIds: List<String> = emptyList()
)

class ThemePreferencesRepository(private val context: Context) {

    private object Keys {
        val SELECTED_STYLE_ID = stringPreferencesKey("selected_style_id")
        val SELECTED_PRESET_ID = stringPreferencesKey("selected_preset_id")
        val SELECTED_THEME_ID = stringPreferencesKey("selected_theme_id")
        val SELECTED_SAVED_CUSTOM_ID = stringPreferencesKey("selected_saved_custom_id")
        val SAVED_CUSTOM_THEME_JSONS = stringSetPreferencesKey("saved_custom_theme_jsons")
        val CUSTOM_THEME_PROMPT = stringPreferencesKey("custom_theme_prompt")
        val CALM_QUEUE_IDS = stringSetPreferencesKey("calm_queue_ids")
    }

    val preferences: Flow<SavedThemePreferences> = context.shurThemeDataStore.data.map { prefs ->
        val decodedDrafts = prefs[Keys.SAVED_CUSTOM_THEME_JSONS]
            .orEmpty()
            .mapNotNull { json ->
                when (val result = CustomThemeJsonEngine.validateAndBuild(json)) {
                    is CustomThemeValidationResult.Valid -> result.draft
                    is CustomThemeValidationResult.Invalid -> null
                }
            }
            .sortedBy { it.name.lowercase() }

        val legacyThemeId = ShurThemeId.fromStorageKey(prefs[Keys.SELECTED_THEME_ID])
        val savedStyleRaw = prefs[Keys.SELECTED_STYLE_ID]
        val (resolvedStyle, resolvedPreset) = if (savedStyleRaw != null) {
            val style = ShurStyleId.fromStorageKey(savedStyleRaw)
            val preset = prefs[Keys.SELECTED_PRESET_ID]
                ?.takeIf { candidate -> ShurPresets.presetsForStyle(style).any { it.id == candidate } }
                ?: ShurPresets.defaultPresetIdForStyle(style)
            style to preset
        } else {
            ShurPresets.defaultStyleAndPresetForLegacyId(legacyThemeId)
        }

        SavedThemePreferences(
            selectedStyleId = resolvedStyle,
            selectedPresetId = resolvedPreset,
            selectedThemeId = legacyThemeId,
            selectedSavedCustomId = prefs[Keys.SELECTED_SAVED_CUSTOM_ID],
            savedCustomThemes = decodedDrafts,
            customThemePrompt = prefs[Keys.CUSTOM_THEME_PROMPT].orEmpty(),
            calmQueueIds = prefs[Keys.CALM_QUEUE_IDS]?.toList().orEmpty()
        )
    }.flowOn(Dispatchers.Default)

    suspend fun saveStyleAndPreset(styleId: ShurStyleId, presetId: String) = withContext(Dispatchers.IO) {
        val validPreset = ShurPresets.presetsForStyle(styleId).firstOrNull { it.id == presetId }
            ?: ShurPresets.presetsForStyle(styleId).first()
        context.shurThemeDataStore.edit { prefs ->
            prefs[Keys.SELECTED_STYLE_ID] = styleId.storageKey
            prefs[Keys.SELECTED_PRESET_ID] = validPreset.id
            prefs[Keys.SELECTED_THEME_ID] = ShurPresets.legacyThemeIdForStyleAndPreset(styleId, validPreset.isDark).storageKey
            prefs.remove(Keys.SELECTED_SAVED_CUSTOM_ID)
        }
    }

    suspend fun saveThemeId(themeId: ShurThemeId) = withContext(Dispatchers.IO) {
        val (styleId, presetId) = ShurPresets.defaultStyleAndPresetForLegacyId(themeId)
        context.shurThemeDataStore.edit { prefs ->
            prefs[Keys.SELECTED_THEME_ID] = themeId.storageKey
            if (themeId != ShurThemeId.CUSTOM) {
                prefs[Keys.SELECTED_STYLE_ID] = styleId.storageKey
                prefs[Keys.SELECTED_PRESET_ID] = presetId
                prefs.remove(Keys.SELECTED_SAVED_CUSTOM_ID)
            }
        }
    }

    suspend fun selectSavedCustomTheme(customThemeId: String, styleId: ShurStyleId) = withContext(Dispatchers.IO) {
        context.shurThemeDataStore.edit { prefs ->
            prefs[Keys.SELECTED_SAVED_CUSTOM_ID] = customThemeId
            prefs[Keys.SELECTED_STYLE_ID] = styleId.storageKey
            prefs[Keys.SELECTED_THEME_ID] = ShurThemeId.CUSTOM.storageKey
        }
    }

    suspend fun saveValidatedCustomTheme(
        draft: GeneratedThemeDraft,
        prompt: String,
        styleId: ShurStyleId
    ) = withContext(Dispatchers.IO) {
        val taggedDraft = draft.copy(styleId = styleId)
        val serialized = CustomThemeJsonEngine.serializeDraft(taggedDraft)
        context.shurThemeDataStore.edit { prefs ->
            val current = prefs[Keys.SAVED_CUSTOM_THEME_JSONS].orEmpty()
                .filterNot { existingJson ->
                    val parsed = CustomThemeJsonEngine.validateAndBuild(existingJson)
                    parsed is CustomThemeValidationResult.Valid && parsed.draft.id == taggedDraft.id
                }
                .toSet()
            prefs[Keys.SAVED_CUSTOM_THEME_JSONS] = current + serialized
            prefs[Keys.SELECTED_SAVED_CUSTOM_ID] = taggedDraft.id
            prefs[Keys.SELECTED_STYLE_ID] = styleId.storageKey
            prefs[Keys.CUSTOM_THEME_PROMPT] = prompt.trim()
            prefs[Keys.SELECTED_THEME_ID] = ShurThemeId.CUSTOM.storageKey
        }
    }

    suspend fun deleteSavedCustomTheme(customThemeId: String) = withContext(Dispatchers.IO) {
        context.shurThemeDataStore.edit { prefs ->
            val remaining = prefs[Keys.SAVED_CUSTOM_THEME_JSONS].orEmpty()
                .filterNot { existingJson ->
                    val parsed = CustomThemeJsonEngine.validateAndBuild(existingJson)
                    parsed is CustomThemeValidationResult.Valid && parsed.draft.id == customThemeId
                }
                .toSet()
            prefs[Keys.SAVED_CUSTOM_THEME_JSONS] = remaining
            if (prefs[Keys.SELECTED_SAVED_CUSTOM_ID] == customThemeId) {
                prefs.remove(Keys.SELECTED_SAVED_CUSTOM_ID)
                if (prefs[Keys.SELECTED_THEME_ID] == ShurThemeId.CUSTOM.storageKey) {
                    val currentStyle = ShurStyleId.fromStorageKey(prefs[Keys.SELECTED_STYLE_ID])
                    val defaultPreset = ShurPresets.presetsForStyle(currentStyle).first()
                    prefs[Keys.SELECTED_PRESET_ID] = defaultPreset.id
                    prefs[Keys.SELECTED_THEME_ID] = ShurPresets.legacyThemeIdForStyleAndPreset(
                        currentStyle,
                        defaultPreset.isDark
                    ).storageKey
                }
            }
        }
    }

    suspend fun saveCalmQueueIds(ids: List<String>) = withContext(Dispatchers.IO) {
        context.shurThemeDataStore.edit { prefs ->
            prefs[Keys.CALM_QUEUE_IDS] = ids.toSet()
        }
    }
}
