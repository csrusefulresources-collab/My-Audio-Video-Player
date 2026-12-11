package com.mirnasir.myaudiovideoplayer.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.*
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "settings")

class PreferencesRepository(private val context: Context) {

    private object Keys {
        val BACKGROUND_PLAYBACK = booleanPreferencesKey("background_playback")
        val SEEK_INTERVAL_SEC = intPreferencesKey("seek_interval_sec")
        val ENABLE_SEARCH = booleanPreferencesKey("enable_search")
        val SORT_OPTION = stringPreferencesKey("sort_option")
        val SELECTED_FOLDER_URI = stringPreferencesKey("selected_folder_uri")
        val MEDIA_CATEGORY = stringPreferencesKey("media_category")
        val LOGGING_ENABLED = booleanPreferencesKey("logging_enabled")
        val PLAYBACK_SPEED = floatPreferencesKey("playback_speed")
        val REPEAT_MODE = stringPreferencesKey("repeat_mode")
        val LOOP_ENABLED = booleanPreferencesKey("loop_enabled")
        val LOOP_START_MS = longPreferencesKey("loop_start_ms")
        val LOOP_END_MS = longPreferencesKey("loop_end_ms")
    }

    val backgroundPlayback: Flow<Boolean> = context.dataStore.data.map { it[Keys.BACKGROUND_PLAYBACK] ?: false }
    val seekIntervalSec: Flow<Int> = context.dataStore.data.map { it[Keys.SEEK_INTERVAL_SEC] ?: 10 }
    val enableSearch: Flow<Boolean> = context.dataStore.data.map { it[Keys.ENABLE_SEARCH] ?: true }
    val sortOption: Flow<SortOption> = context.dataStore.data.map {
        try {
            SortOption.valueOf(it[Keys.SORT_OPTION] ?: SortOption.A_TO_Z.name)
        } catch (e: Exception) {
            SortOption.A_TO_Z
        }
    }
    val selectedFolderUri: Flow<String?> = context.dataStore.data.map { it[Keys.SELECTED_FOLDER_URI] }
    val mediaCategory: Flow<MediaCategory> = context.dataStore.data.map {
        try {
            MediaCategory.valueOf(it[Keys.MEDIA_CATEGORY] ?: MediaCategory.BOTH.name)
        } catch (e: Exception) {
            MediaCategory.BOTH
        }
    }
    val loggingEnabled: Flow<Boolean> = context.dataStore.data.map { it[Keys.LOGGING_ENABLED] ?: false }
    val playbackSpeed: Flow<Float> = context.dataStore.data.map { it[Keys.PLAYBACK_SPEED] ?: 1.0f }
    val repeatMode: Flow<RepeatMode> = context.dataStore.data.map {
        try {
            RepeatMode.valueOf(it[Keys.REPEAT_MODE] ?: RepeatMode.OFF.name)
        } catch (e: Exception) {
            RepeatMode.OFF
        }
    }
    val loopEnabled: Flow<Boolean> = context.dataStore.data.map { it[Keys.LOOP_ENABLED] ?: false }
    val loopStartMs: Flow<Long> = context.dataStore.data.map { it[Keys.LOOP_START_MS] ?: 0L }
    val loopEndMs: Flow<Long> = context.dataStore.data.map { it[Keys.LOOP_END_MS] ?: 0L }

    suspend fun setBackgroundPlayback(enabled: Boolean) {
        context.dataStore.edit { it[Keys.BACKGROUND_PLAYBACK] = enabled }
    }

    suspend fun setSeekIntervalSec(seconds: Int) {
        if (seconds in 1..300) {
            context.dataStore.edit { it[Keys.SEEK_INTERVAL_SEC] = seconds }
        }
    }

    suspend fun setEnableSearch(enabled: Boolean) {
        context.dataStore.edit { it[Keys.ENABLE_SEARCH] = enabled }
    }

    suspend fun setSortOption(option: SortOption) {
        context.dataStore.edit { it[Keys.SORT_OPTION] = option.name }
    }

    suspend fun setSelectedFolderUri(uri: String?) {
        context.dataStore.edit {
            if (uri == null) it.remove(Keys.SELECTED_FOLDER_URI)
            else it[Keys.SELECTED_FOLDER_URI] = uri
        }
    }

    suspend fun setMediaCategory(category: MediaCategory) {
        context.dataStore.edit { it[Keys.MEDIA_CATEGORY] = category.name }
    }

    suspend fun setLoggingEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.LOGGING_ENABLED] = enabled }
    }

    suspend fun setPlaybackSpeed(speed: Float) {
        context.dataStore.edit { it[Keys.PLAYBACK_SPEED] = speed }
    }

    suspend fun setRepeatMode(mode: RepeatMode) {
        context.dataStore.edit { it[Keys.REPEAT_MODE] = mode.name }
    }

    suspend fun setLoopEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.LOOP_ENABLED] = enabled }
    }

    suspend fun setLoopPoints(startMs: Long, endMs: Long) {
        context.dataStore.edit {
            it[Keys.LOOP_START_MS] = startMs
            it[Keys.LOOP_END_MS] = endMs
        }
    }
}
