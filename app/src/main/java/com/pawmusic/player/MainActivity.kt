package com.pawmusic.player

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.viewmodel.compose.viewModel
import com.pawmusic.player.ui.folder.FolderPickerViewModelFactory
import com.pawmusic.player.ui.library.LibraryViewModelFactory
import com.pawmusic.player.ui.PAwMusicScreen
import com.pawmusic.player.ui.theme.PAwMusicTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val app = application as PAwMusicApp
        setContent {
            PAwMusicTheme {
                PAwMusicScreen(
                    folderViewModel = viewModel(
                        factory = FolderPickerViewModelFactory(
                            appPreferences = app.preferences,
                            contentResolver = contentResolver,
                        ),
                    ),
                    libraryViewModelFactory = LibraryViewModelFactory(
                        appPreferences = app.preferences,
                        contentResolver = contentResolver,
                        cacheDir = cacheDir,
                        context = applicationContext,
                    ),
                    appPreferences = app.preferences,
                )
            }
        }

    }
}
