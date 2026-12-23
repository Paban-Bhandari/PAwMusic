package com.pawmusic.player

import android.os.Bundle
import android.Manifest
import android.os.Build
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import com.pawmusic.player.ui.folder.FolderPickerViewModelFactory
import com.pawmusic.player.ui.library.LibraryViewModelFactory
import com.pawmusic.player.ui.PAwMusicScreen
import com.pawmusic.player.ui.theme.PAwMusicTheme

class MainActivity : ComponentActivity() {
    private val requestNotificationPermission =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        requestNotificationPermissionIfNeeded()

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

    private fun requestNotificationPermissionIfNeeded() {
        if (
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.POST_NOTIFICATIONS,
            ) != android.content.pm.PackageManager.PERMISSION_GRANTED
        ) {
            requestNotificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }
}
