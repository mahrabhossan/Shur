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
    val selectedThemeId: ShurThemeId = ShurThemeId.MINIMAL,
    val selectedSavedCustomId: String? = null,
    val savedCustomThemes: List<GeneratedThemeDraft> = emptyList(),
    val customThemePrompt: String = "",
    val calmQueueIds: List<String> = emptyList()
)

class ThemePreferencesRepository(private val context: Context) {

    private object Keys {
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

        SavedThemePreferences(
            selectedThemeId = ShurThemeId.fromStorageKey(prefs[Keys.SELECTED_THEME_ID]),
            selectedSavedCustomId = prefs[Keys.SELECTED_SAVED_CUSTOM_ID],
            savedCustomThemes = decodedDrafts,
            customThemePrompt = prefs[Keys.CUSTOM_THEME_PROMPT].orEmpty(),
            calmQueueIds = prefs[Keys.CALM_QUEUE_IDS]?.toList().orEmpty()
        )
    }.flowOn(Dispatchers.Default)

    suspend fun saveThemeId(themeId: ShurThemeId) = withContext(Dispatchers.IO) {
        context.shurThemeDataStore.edit { prefs ->
            prefs[Keys.SELECTED_THEME_ID] = themeId.storageKey
        }
    }

    suspend fun selectSavedCustomTheme(customThemeId: String) = withContext(Dispatchers.IO) {
        context.shurThemeDataStore.edit { prefs ->
            prefs[Keys.SELECTED_SAVED_CUSTOM_ID] = customThemeId
            prefs[Keys.SELECTED_THEME_ID] = ShurThemeId.CUSTOM.storageKey
        }
    }

    suspend fun saveValidatedCustomTheme(draft: GeneratedThemeDraft, prompt: String) = withContext(Dispatchers.IO) {
        val serialized = CustomThemeJsonEngine.serializeDraft(draft)
        context.shurThemeDataStore.edit { prefs ->
            val current = prefs[Keys.SAVED_CUSTOM_THEME_JSONS].orEmpty()
                .filterNot { existingJson ->
                    val parsed = CustomThemeJsonEngine.validateAndBuild(existingJson)
                    parsed is CustomThemeValidationResult.Valid && parsed.draft.id == draft.id
                }
                .toSet()
            prefs[Keys.SAVED_CUSTOM_THEME_JSONS] = current + serialized
            prefs[Keys.SELECTED_SAVED_CUSTOM_ID] = draft.id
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
                    prefs[Keys.SELECTED_THEME_ID] = ShurThemeId.MINIMAL.storageKey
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
