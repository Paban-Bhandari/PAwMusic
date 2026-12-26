package com.pawmusic.player.data.cache

import org.json.JSONArray
import org.json.JSONException

object SongOrderCodec {
    fun encode(songIds: List<String>): String {
        val json = JSONArray()
        songIds.forEach(json::put)
        return json.toString()
    }

    fun decode(value: String): List<String>? {
        return try {
            val json = JSONArray(value)
            buildList(json.length()) {
                for (index in 0 until json.length()) {
                    add(json.getString(index))
                }
            }
        } catch (_: JSONException) {
            null
        } catch (_: IllegalArgumentException) {
            null
        }
    }
}
