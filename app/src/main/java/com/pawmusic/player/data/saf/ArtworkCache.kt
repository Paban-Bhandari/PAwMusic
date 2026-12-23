package com.pawmusic.player.data.saf

import android.net.Uri
import android.util.Log
import java.io.File
import java.io.IOException
import java.security.MessageDigest

class ArtworkCache(cacheDir: File) {
    private val artworkDir = File(cacheDir, "album_art")

    fun cache(uri: Uri, bytes: ByteArray): Uri? {
        if (bytes.isEmpty()) {
            return null
        }

        return try {
            if (!artworkDir.exists() && !artworkDir.mkdirs()) {
                return null
            }

            val file = File(artworkDir, "${sha256(uri.toString())}.jpg")
            if (!file.exists()) {
                file.writeBytes(bytes)
            }
            Uri.fromFile(file)
        } catch (error: IOException) {
            Log.e(TAG, "Unable to cache album art", error)
            null
        }
    }

    private fun sha256(value: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(value.toByteArray())
        return buildString(digest.size * 2) {
            digest.forEach { byte ->
                append(String.format("%02x", byte.toInt() and 0xff))
            }
        }
    }

    private companion object {
        const val TAG = "ArtworkCache"
    }
}
