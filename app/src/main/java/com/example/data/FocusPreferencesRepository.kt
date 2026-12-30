package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.core.state.BreakAudioMode
import com.example.core.state.FocusTimerEngine
import com.example.core.state.FocusTimerState
import com.example.core.state.LibrarySortConfig
import com.example.core.state.LibrarySortOption
import com.example.core.state.SleepTimerEngine
import com.example.core.state.TimerPreset
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

private val Context.shurFocusDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "shur_focus_preferences"
)

data class SavedFocusPreferences(
    val selectedPreset: TimerPreset = TimerPreset.FOCUS_25_5,
    val customFocusMinutes: Int = 25,
    val customBreakMinutes: Int = 5,
    val breakAudioMode: BreakAudioMode = BreakAudioMode.PAUSE,
    val playlistKey: String = FocusTimerState.PLAYLIST_KEY_CALM_QUEUE,
    val dailyFocusSeconds: Map<String, Int> = emptyMap(),
    val onlineWifiOnly: Boolean = false,
    val onlineAutoplay: Boolean = true,
    val playbackSpeed: Float = SleepTimerEngine.DEFAULT_SPEED,
    val librarySort: LibrarySortConfig = LibrarySortConfig()
)

class FocusPreferencesRepository(private val context: Context) {

    private object Keys {
        val SELECTED_PRESET = stringPreferencesKey("selected_preset")
        val CUSTOM_FOCUS_MINUTES = intPreferencesKey("custom_focus_minutes")
        val CUSTOM_BREAK_MINUTES = intPreferencesKey("custom_break_minutes")
        val BREAK_AUDIO_MODE = stringPreferencesKey("break_audio_mode")
        val FOCUS_PLAYLIST_KEY = stringPreferencesKey("focus_playlist_key")
        val DAILY_FOCUS_HISTORY = stringPreferencesKey("daily_focus_history")
        val ONLINE_WIFI_ONLY = booleanPreferencesKey("online_wifi_only")
        val ONLINE_AUTOPLAY = booleanPreferencesKey("online_autoplay")
        val PLAYBACK_SPEED = floatPreferencesKey("playback_speed")
        val LIBRARY_SORT_OPTION = stringPreferencesKey("library_sort_option")
        val LIBRARY_SORT_ASCENDING = booleanPreferencesKey("library_sort_ascending")
    }

    val preferences: Flow<SavedFocusPreferences> = context.shurFocusDataStore.data.map { prefs ->
        val preset = TimerPreset.entries.firstOrNull {
            it.name == prefs[Keys.SELECTED_PRESET]
        } ?: TimerPreset.FOCUS_25_5
        SavedFocusPreferences(
            selectedPreset = preset,
            customFocusMinutes = (prefs[Keys.CUSTOM_FOCUS_MINUTES] ?: 25)
                .coerceIn(FocusTimerState.MIN_FOCUS_MINUTES, FocusTimerState.MAX_FOCUS_MINUTES),
            customBreakMinutes = (prefs[Keys.CUSTOM_BREAK_MINUTES] ?: 5)
                .coerceIn(FocusTimerState.MIN_BREAK_MINUTES, FocusTimerState.MAX_BREAK_MINUTES),
            breakAudioMode = BreakAudioMode.fromStorageKey(prefs[Keys.BREAK_AUDIO_MODE]),
            playlistKey = prefs[Keys.FOCUS_PLAYLIST_KEY] ?: FocusTimerState.PLAYLIST_KEY_CALM_QUEUE,
            dailyFocusSeconds = FocusTimerEngine.decodeDailyHistory(
                prefs[Keys.DAILY_FOCUS_HISTORY].orEmpty()
            ),
            onlineWifiOnly = prefs[Keys.ONLINE_WIFI_ONLY] ?: false,
            onlineAutoplay = prefs[Keys.ONLINE_AUTOPLAY] ?: true,
            playbackSpeed = SleepTimerEngine.clampSpeed(
                prefs[Keys.PLAYBACK_SPEED] ?: SleepTimerEngine.DEFAULT_SPEED
            ),
            librarySort = run {
                val option = LibrarySortOption.fromStorageKey(prefs[Keys.LIBRARY_SORT_OPTION])
                val ascending = prefs[Keys.LIBRARY_SORT_ASCENDING] ?: option.defaultAscending
                LibrarySortConfig(option = option, ascending = ascending)
            }
        )
    }.flowOn(Dispatchers.Default)

    suspend fun saveSettings(
        preset: TimerPreset,
        customFocusMinutes: Int,
        customBreakMinutes: Int,
        breakAudioMode: BreakAudioMode,
        playlistKey: String
    ) = withContext(Dispatchers.IO) {
        context.shurFocusDataStore.edit { prefs ->
            prefs[Keys.SELECTED_PRESET] = preset.name
            prefs[Keys.CUSTOM_FOCUS_MINUTES] = customFocusMinutes
            prefs[Keys.CUSTOM_BREAK_MINUTES] = customBreakMinutes
            prefs[Keys.BREAK_AUDIO_MODE] = breakAudioMode.storageKey
            prefs[Keys.FOCUS_PLAYLIST_KEY] = playlistKey
        }
    }

    suspend fun saveDailyFocusHistory(history: Map<String, Int>) = withContext(Dispatchers.IO) {
        context.shurFocusDataStore.edit { prefs ->
            prefs[Keys.DAILY_FOCUS_HISTORY] = FocusTimerEngine.encodeDailyHistory(history)
        }
    }

    suspend fun saveOnlineWifiOnly(wifiOnly: Boolean) = withContext(Dispatchers.IO) {
        context.shurFocusDataStore.edit { prefs ->
            prefs[Keys.ONLINE_WIFI_ONLY] = wifiOnly
        }
    }

    suspend fun saveOnlineAutoplay(autoplay: Boolean) = withContext(Dispatchers.IO) {
        context.shurFocusDataStore.edit { prefs ->
            prefs[Keys.ONLINE_AUTOPLAY] = autoplay
        }
    }

    suspend fun savePlaybackSpeed(speed: Float) = withContext(Dispatchers.IO) {
        context.shurFocusDataStore.edit { prefs ->
            prefs[Keys.PLAYBACK_SPEED] = SleepTimerEngine.clampSpeed(speed)
        }
    }

    suspend fun saveLibrarySort(config: LibrarySortConfig) = withContext(Dispatchers.IO) {
        context.shurFocusDataStore.edit { prefs ->
            prefs[Keys.LIBRARY_SORT_OPTION] = config.option.name
            prefs[Keys.LIBRARY_SORT_ASCENDING] = config.ascending
        }
    }

    companion object {
        fun todayDateKey(): String =
            SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Calendar.getInstance().time)

        fun recentDayEntries(history: Map<String, Int>, days: Int = 7): List<Triple<String, String, Int>> {
            val keyFormat = SimpleDateFormat("yyyy-MM-dd", Locale.US)
            val labelFormat = SimpleDateFormat("EEE", Locale.getDefault())
            val cal = Calendar.getInstance()
            cal.add(Calendar.DAY_OF_YEAR, -(days - 1))
            return buildList {
                repeat(days) {
                    val key = keyFormat.format(cal.time)
                    val label = labelFormat.format(cal.time).take(2)
                    val minutes = (history[key] ?: 0) / 60
                    add(Triple(key, label, minutes))
                    cal.add(Calendar.DAY_OF_YEAR, 1)
                }
            }
        }
    }
}
