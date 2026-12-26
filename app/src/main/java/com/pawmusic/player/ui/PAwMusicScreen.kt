package com.pawmusic.player.ui

import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalContext
import com.pawmusic.player.ui.folder.FolderPickerScreen
import com.pawmusic.player.ui.folder.FolderPickerUiState
import com.pawmusic.player.ui.folder.FolderPickerViewModel
import com.pawmusic.player.data.datastore.AppPreferences
import com.pawmusic.player.ui.library.LibraryScreen
import com.pawmusic.player.ui.library.LibraryViewModel
import com.pawmusic.player.ui.library.LibraryViewModelFactory
import com.pawmusic.player.ui.player.PlayerViewModel
import com.pawmusic.player.ui.player.PlayerViewModelFactory

@Composable
fun PAwMusicScreen(
    folderViewModel: FolderPickerViewModel,
    libraryViewModelFactory: LibraryViewModelFactory,
    appPreferences: AppPreferences,
) {
    val folderState by folderViewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val libraryViewModel: LibraryViewModel =
        viewModel(factory = libraryViewModelFactory)

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        folderViewModel.refreshPermission()
    }

    when (folderState) {
        is FolderPickerUiState.Ready -> {
            val playerViewModel: PlayerViewModel = viewModel(
                factory = PlayerViewModelFactory(
                    context = context,
                    libraryViewModel = libraryViewModel,
                    appPreferences = appPreferences,
                ),
            )
            LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
                libraryViewModel.syncOnResume()
            }
            LibraryScreen(
                viewModel = libraryViewModel,
                playerViewModel = playerViewModel,
                folderViewModel = folderViewModel,
            )
        }
        else -> {
            FolderPickerScreen(
                viewModel = folderViewModel,
                onNewFolderSelected = { uri ->
                    libraryViewModel.scanSelectedFolder(uri)
                },
            )
        }
    }
}
