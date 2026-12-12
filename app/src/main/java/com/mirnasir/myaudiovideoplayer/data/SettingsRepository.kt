package com.mirnasir.myaudiovideoplayer.data

import android.content.Context
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.mirnasir.myaudiovideoplayer.effects.CustomPreset
import com.mirnasir.myaudiovideoplayer.effects.EffectsState
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore(name = "settings")

class SettingsRepository(context: Context) {
    private val store = context.applicationContext.dataStore

    private object K {
        val sort = stringPreferencesKey("sort_mode")
        val background = booleanPreferencesKey("background_playback")
        val interval = intPreferencesKey("seek_interval_sec")
        val search = booleanPreferencesKey("search_enabled")
        val logging = booleanPreferencesKey("logging_enabled")
        val folderKind = stringPreferencesKey("folder_kind")
        val folderTree = booleanPreferencesKey("folder_is_tree")
        val folderValue = stringPreferencesKey("folder_value")
        val folderName = stringPreferencesKey("folder_name")
        val repeat = intPreferencesKey("repeat_mode")
        val announce = booleanPreferencesKey("announce_playback")
        val effects = stringPreferencesKey("effects_json")
        val presets = stringPreferencesKey("custom_presets_json")
    }

    val settings: Flow<AppSettings> = store.data.map { p ->
        val value = p[K.folderValue]
        val folder = if (value != null) FolderSelection(
            kind = runCatching { MediaKind.valueOf(p[K.folderKind] ?: "AUDIO") }.getOrDefault(MediaKind.AUDIO),
            isTree = p[K.folderTree] ?: false,
            value = value,
            displayName = p[K.folderName] ?: "Selected folder"
        ) else null
        AppSettings(
            sortMode = runCatching { SortMode.valueOf(p[K.sort] ?: "NAME_ASC") }.getOrDefault(SortMode.NAME_ASC),
            backgroundPlayback = p[K.background] ?: false,
            seekIntervalSec = p[K.interval] ?: 10,
            searchEnabled = p[K.search] ?: true,
            loggingEnabled = p[K.logging] ?: true,
            folder = folder,
            repeatMode = p[K.repeat] ?: 0,
            announcePlayback = p[K.announce] ?: false
        )
    }

    val effects: Flow<EffectsState> = store.data.map { EffectsState.fromJson(it[K.effects]) }
    val customPresets: Flow<List<CustomPreset>> = store.data.map { CustomPreset.listFromJson(it[K.presets]) }

    private suspend fun <T> put(key: Preferences.Key<T>, value: T) {
        store.edit { it[key] = value }
    }

    suspend fun setSort(v: SortMode) = put(K.sort, v.name)
    suspend fun setBackground(v: Boolean) = put(K.background, v)
    suspend fun setInterval(v: Int) = put(K.interval, v)
    suspend fun setSearch(v: Boolean) = put(K.search, v)
    suspend fun setLogging(v: Boolean) = put(K.logging, v)
    suspend fun setRepeat(v: Int) = put(K.repeat, v)
    suspend fun setAnnounce(v: Boolean) = put(K.announce, v)
    suspend fun saveEffects(v: EffectsState) = put(K.effects, v.toJson())
    suspend fun savePresets(v: List<CustomPreset>) = put(K.presets, CustomPreset.listToJson(v))

    suspend fun setFolder(f: FolderSelection) {
        store.edit {
            it[K.folderKind] = f.kind.name
            it[K.folderTree] = f.isTree
            it[K.folderValue] = f.value
            it[K.folderName] = f.displayName
        }
    }
}
