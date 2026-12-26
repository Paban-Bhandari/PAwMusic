package com.pawmusic.player.data.cache

import com.pawmusic.player.data.model.Playlist
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

object PlaylistCacheCodec {
    fun encode(playlists: List<Playlist>): String {
        val json = JSONArray()
        playlists.forEach { playlist ->
            val songUris = JSONArray()
            playlist.songUris.forEach(songUris::put)
            json.put(
                JSONObject()
                    .put(KEY_ID, playlist.id)
                    .put(KEY_NAME, playlist.name)
                    .put(KEY_SONG_URIS, songUris),
            )
        }
        return json.toString()
    }

    fun decode(value: String): List<Playlist>? {
        return try {
            val json = JSONArray(value)
            buildList(json.length()) {
                for (index in 0 until json.length()) {
                    val item = json.getJSONObject(index)
                    val songUris = item.getJSONArray(KEY_SONG_URIS)
                    add(
                        Playlist(
                            id = item.getString(KEY_ID),
                            name = item.getString(KEY_NAME),
                            songUris = buildList(songUris.length()) {
                                for (songIndex in 0 until songUris.length()) {
                                    add(songUris.getString(songIndex))
                                }
                            },
                        ),
                    )
                }
            }
        } catch (_: JSONException) {
            null
        } catch (_: IllegalArgumentException) {
            null
        }
    }

    private const val KEY_ID = "id"
    private const val KEY_NAME = "name"
    private const val KEY_SONG_URIS = "song_uris"
}
