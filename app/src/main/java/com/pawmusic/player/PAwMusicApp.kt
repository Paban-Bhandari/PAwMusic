package com.pawmusic.player

import android.app.Application
import com.pawmusic.player.data.datastore.AppPreferences

class PAwMusicApp : Application() {
    val preferences by lazy { AppPreferences(this) }
}
