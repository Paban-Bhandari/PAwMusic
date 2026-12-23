package com.pawmusic.player.data.datastore

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.pawmusic.player.data.cache.SongCacheCodec
import com.pawmusic.player.data.model.PlaybackState
import com.pawmusic.player.data.model.SortDirection
import com.pawmusic.player.data.model.SortField
import com.pawmusic.player.data.model.SortPreference
import com.pawmusic.player.data.model.Song
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore(name = "pawmusic_preferences")
private val INSTALL_MARKER = longPreferencesKey("install_marker")
private val STATE_VERSION = intPreferencesKey("state_version")
private const val CURRENT_STATE_VERSION = 2

internal fun advanceStateVersion(preferences: MutablePreferences) {
    if ((preferences[STATE_VERSION] ?: 0) < CURRENT_STATE_VERSION) {
        preferences[STATE_VERSION] = CURRENT_STATE_VERSION
    }
    preferences.remove(INSTALL_MARKER)
}

class AppPreferences(context: Context) {
    private val dataStore = context.dataStore

    val folderUri: Flow<String?> = dataStore.data.map { preferences ->
        preferences[FOLDER_URI]
    }

    val playbackState: Flow<PlaybackState> = dataStore.data.map { preferences ->
        PlaybackState(
            songId = preferences[LAST_SONG_ID],
            positionMs = preferences[LAST_POSITION_MS] ?: 0L,
        )
    }

    val sortPreference: Flow<SortPreference> = dataStore.data.map { preferences ->
        val field = SortField.entries.firstOrNull {
            it.name == preferences[SORT_FIELD]
        } ?: SortField.TITLE
        val direction = SortDirection.entries.firstOrNull {
            it.name == preferences[SORT_DIRECTION]
        } ?: SortDirection.ASCENDING
        SortPreference(field, direction)
    }

    val cachedSongs: Flow<List<Song>?> = dataStore.data.map { preferences ->
        preferences[SONG_CACHE_JSON]?.let(SongCacheCodec::decode)
    }

    suspend fun saveFolderUri(uri: String) {
        dataStore.edit { preferences ->
            preferences[FOLDER_URI] = uri
            preferences.remove(LAST_SONG_ID)
            preferences.remove(LAST_POSITION_MS)
            preferences.remove(SONG_CACHE_JSON)
        }
    }

    suspend fun clearFolderUri() {
        dataStore.edit { preferences ->
            preferences.remove(FOLDER_URI)
            preferences.remove(LAST_SONG_ID)
            preferences.remove(LAST_POSITION_MS)
            preferences.remove(SONG_CACHE_JSON)
        }
    }

    suspend fun savePlaybackState(songId: String, positionMs: Long) {
        dataStore.edit { preferences ->
            preferences[LAST_SONG_ID] = songId
            preferences[LAST_POSITION_MS] = positionMs.coerceAtLeast(0L)
        }
    }

    suspend fun saveSortPreference(preference: SortPreference) {
        dataStore.edit { preferences ->
            preferences[SORT_FIELD] = preference.field.name
            preferences[SORT_DIRECTION] = preference.direction.name
        }
    }

    suspend fun saveSongCache(songs: List<Song>) {
        dataStore.edit { preferences ->
            preferences[SONG_CACHE_JSON] = SongCacheCodec.encode(songs)
        }
    }

    suspend fun ensureCurrentStateVersion() {
        dataStore.edit { preferences ->
            advanceStateVersion(preferences)
        }
    }

    private companion object {
        val FOLDER_URI = stringPreferencesKey("folder_uri")
        val LAST_SONG_ID = stringPreferencesKey("last_song_id")
        val LAST_POSITION_MS = androidx.datastore.preferences.core.longPreferencesKey(
            "last_position_ms",
        )
        val SORT_FIELD = stringPreferencesKey("sort_field")
        val SORT_DIRECTION = stringPreferencesKey("sort_direction")
        val SONG_CACHE_JSON = stringPreferencesKey("song_cache_json")
    }
}
