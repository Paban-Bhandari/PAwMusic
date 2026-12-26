package com.pawmusic.player.data.datastore

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.pawmusic.player.data.cache.PlaylistCacheCodec
import com.pawmusic.player.data.cache.SongCacheCodec
import com.pawmusic.player.data.cache.SongOrderCodec
import com.pawmusic.player.data.model.PlaybackState
import com.pawmusic.player.data.model.Playlist
import com.pawmusic.player.data.model.Song
import com.pawmusic.player.data.model.addSong
import com.pawmusic.player.data.model.removePlaylist
import com.pawmusic.player.data.model.removeSong
import com.pawmusic.player.data.model.renamePlaylist
import com.pawmusic.player.data.model.replacePlaylistSongs
import com.pawmusic.player.data.model.shuffledPlaylistOrder
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.util.UUID

private val Context.dataStore by preferencesDataStore(name = "pawmusic_preferences")
private val INSTALL_MARKER = longPreferencesKey("install_marker")
private val STATE_VERSION = intPreferencesKey("state_version")
private val AUTO_SYNC = booleanPreferencesKey("auto_sync")
private const val CURRENT_STATE_VERSION = 2

internal fun advanceStateVersion(preferences: MutablePreferences) {
    if ((preferences[STATE_VERSION] ?: 0) < CURRENT_STATE_VERSION) {
        preferences[STATE_VERSION] = CURRENT_STATE_VERSION
    }
    preferences.remove(INSTALL_MARKER)
}

internal fun Preferences.autoSyncEnabled(): Boolean = this[AUTO_SYNC] ?: true

class AppPreferences(context: Context) {
    private val dataStore = context.dataStore

    val autoSync: Flow<Boolean> = dataStore.data.map { preferences ->
        preferences.autoSyncEnabled()
    }

    val folderUri: Flow<String?> = dataStore.data.map { preferences ->
        preferences[FOLDER_URI]
    }

    val playbackState: Flow<PlaybackState> = dataStore.data.map { preferences ->
        PlaybackState(
            songId = preferences[LAST_SONG_ID],
            positionMs = preferences[LAST_POSITION_MS] ?: 0L,
        )
    }

    val cachedSongs: Flow<List<Song>?> = dataStore.data.map { preferences ->
        preferences[SONG_CACHE_JSON]?.let(SongCacheCodec::decode)
    }

    val playlists: Flow<List<Playlist>> = dataStore.data.map { preferences ->
        preferences[PLAYLISTS_JSON]?.let(PlaylistCacheCodec::decode) ?: emptyList()
    }

    val libraryShuffleOrder: Flow<List<String>?> = dataStore.data.map { preferences ->
        preferences[LIBRARY_SHUFFLE_ORDER]?.let(SongOrderCodec::decode)
    }

    suspend fun saveFolderUri(uri: String) {
        dataStore.edit { preferences ->
            preferences[FOLDER_URI] = uri
            preferences.remove(LAST_SONG_ID)
            preferences.remove(LAST_POSITION_MS)
            preferences.remove(SONG_CACHE_JSON)
            preferences.remove(LIBRARY_SHUFFLE_ORDER)
        }
    }

    suspend fun clearFolderUri() {
        dataStore.edit { preferences ->
            preferences.remove(FOLDER_URI)
            preferences.remove(LAST_SONG_ID)
            preferences.remove(LAST_POSITION_MS)
            preferences.remove(SONG_CACHE_JSON)
            preferences.remove(LIBRARY_SHUFFLE_ORDER)
        }
    }

    suspend fun savePlaybackState(songId: String, positionMs: Long) {
        dataStore.edit { preferences ->
            preferences[LAST_SONG_ID] = songId
            preferences[LAST_POSITION_MS] = positionMs.coerceAtLeast(0L)
        }
    }

    suspend fun saveLibraryShuffleOrder(songIds: List<String>) {
        dataStore.edit { preferences ->
            preferences[LIBRARY_SHUFFLE_ORDER] = SongOrderCodec.encode(songIds)
        }
    }

    suspend fun saveAutoSyncEnabled(enabled: Boolean) {
        dataStore.edit { preferences ->
            preferences[AUTO_SYNC] = enabled
        }
    }

    suspend fun createPlaylist(name: String) {
        val normalizedName = name.trim()
        require(normalizedName.isNotEmpty())
        val playlist = Playlist(
            id = UUID.randomUUID().toString(),
            name = normalizedName,
            songUris = emptyList(),
        )
        updatePlaylists { playlists -> playlists + playlist }
    }

    suspend fun deletePlaylist(playlistId: String) {
        updatePlaylists { playlists -> playlists.removePlaylist(playlistId) }
    }

    suspend fun renamePlaylist(playlistId: String, name: String) {
        val normalizedName = name.trim()
        require(normalizedName.isNotEmpty())
        updatePlaylists { playlists ->
            playlists.renamePlaylist(playlistId, normalizedName)
        }
    }

    suspend fun addSongToPlaylist(playlistId: String, songUri: String) {
        updatePlaylists { playlists -> playlists.addSong(playlistId, songUri) }
    }

    suspend fun removeSongFromPlaylist(playlistId: String, songUri: String) {
        updatePlaylists { playlists -> playlists.removeSong(playlistId, songUri) }
    }

    suspend fun shufflePlaylist(playlistId: String): List<String> {
        var shuffledSongUris = emptyList<String>()
        updatePlaylists { playlists ->
            val playlist = playlists.firstOrNull { it.id == playlistId }
                ?: throw IllegalArgumentException("Unknown playlist: $playlistId")
            shuffledSongUris = playlist.songUris.shuffledPlaylistOrder()
            playlists.replacePlaylistSongs(playlistId, shuffledSongUris)
        }
        return shuffledSongUris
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

    private suspend fun updatePlaylists(
        transform: (List<Playlist>) -> List<Playlist>,
    ) {
        dataStore.edit { preferences ->
            val currentPlaylists = preferences[PLAYLISTS_JSON]
                ?.let(PlaylistCacheCodec::decode)
                ?: emptyList()
            preferences[PLAYLISTS_JSON] = PlaylistCacheCodec.encode(
                transform(currentPlaylists),
            )
        }
    }

    private companion object {
        val FOLDER_URI = stringPreferencesKey("folder_uri")
        val LAST_SONG_ID = stringPreferencesKey("last_song_id")
        val LAST_POSITION_MS = androidx.datastore.preferences.core.longPreferencesKey(
            "last_position_ms",
        )
        val SONG_CACHE_JSON = stringPreferencesKey("song_cache_json")
        val PLAYLISTS_JSON = stringPreferencesKey("playlists_json")
        val LIBRARY_SHUFFLE_ORDER = stringPreferencesKey("library_shuffle_order")
    }
}
