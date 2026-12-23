package com.pawmusic.player.data.cache

import android.net.Uri
import com.pawmusic.player.data.model.Song
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

object SongCacheCodec {
    fun encode(songs: List<Song>): String {
        val json = JSONArray()
        songs.forEach { song ->
            json.put(
                JSONObject()
                    .put(KEY_ID, song.id)
                    .put(KEY_URI, song.uri.toString())
                    .put(KEY_TITLE, song.title)
                    .put(KEY_ARTIST, song.artist)
                    .put(KEY_DURATION_MS, song.durationMs)
                    .put(KEY_DATE_MODIFIED_MS, song.dateModifiedMs)
                    .put(KEY_ALBUM_ART_URI, song.albumArtUri?.toString()),
            )
        }
        return json.toString()
    }

    fun decode(value: String): List<Song>? {
        return try {
            val json = JSONArray(value)
            buildList(json.length()) {
                for (index in 0 until json.length()) {
                    val item = json.getJSONObject(index)
                    add(
                        Song(
                            id = item.getString(KEY_ID),
                            uri = Uri.parse(item.getString(KEY_URI)),
                            title = item.getString(KEY_TITLE),
                            artist = item.optString(KEY_ARTIST)
                                .takeIf { it.isNotEmpty() && it != "null" },
                            durationMs = item.optLong(KEY_DURATION_MS),
                            dateModifiedMs = item.optLong(KEY_DATE_MODIFIED_MS),
                            albumArtUri = item.optString(KEY_ALBUM_ART_URI)
                                .takeIf { it.isNotEmpty() && it != "null" }
                                ?.let(Uri::parse),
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
    private const val KEY_URI = "uri"
    private const val KEY_TITLE = "title"
    private const val KEY_ARTIST = "artist"
    private const val KEY_DURATION_MS = "duration_ms"
    private const val KEY_DATE_MODIFIED_MS = "date_modified_ms"
    private const val KEY_ALBUM_ART_URI = "album_art_uri"
}
