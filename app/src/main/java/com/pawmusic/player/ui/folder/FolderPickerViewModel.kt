package com.pawmusic.player.ui.folder

import android.content.ContentResolver
import android.content.Intent
import android.net.Uri
import android.provider.DocumentsContract
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.pawmusic.player.data.datastore.AppPreferences
import com.pawmusic.player.data.saf.SafFolderRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.io.FileNotFoundException

sealed interface FolderPickerUiState {
    data object Loading : FolderPickerUiState
    data object Restoring : FolderPickerUiState
    data object NeedsFolder : FolderPickerUiState
    data class Ready(val folderName: String) : FolderPickerUiState
    data object PermissionLost : FolderPickerUiState
    data object Error : FolderPickerUiState
}

class FolderPickerViewModel(
    private val appPreferences: AppPreferences,
    private val contentResolver: ContentResolver,
) : ViewModel() {
    private val folderRepository = SafFolderRepository(contentResolver)
    private val _uiState =
        MutableStateFlow<FolderPickerUiState>(FolderPickerUiState.Restoring)
    val uiState: StateFlow<FolderPickerUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            appPreferences.ensureCurrentStateVersion()
            appPreferences.folderUri.collectLatest { uriString ->
                if (uriString == null) {
                    _uiState.value = FolderPickerUiState.NeedsFolder
                } else {
                    validateFolderUri(uriString)
                }
            }
        }
    }

    fun onFolderSelected(
        uri: Uri,
        onNewFolder: (() -> Unit)? = null,
    ) {
        viewModelScope.launch {
            try {
                val previousUri = appPreferences.folderUri.first()
                val isNewFolder = previousUri != uri.toString()
                contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION,
                )
                val folderName = folderRepository.getFolderName(uri)
                if (isNewFolder) {
                    appPreferences.saveFolderUri(uri.toString())
                }
                _uiState.value = FolderPickerUiState.Ready(folderName)
                if (isNewFolder) {
                    onNewFolder?.invoke()
                }
            } catch (_: SecurityException) {
                appPreferences.clearFolderUri()
                _uiState.value = FolderPickerUiState.Error
            } catch (_: FileNotFoundException) {
                appPreferences.clearFolderUri()
                _uiState.value = FolderPickerUiState.Error
            }
        }
    }

    fun refreshPermission() {
        viewModelScope.launch {
            val uriString = appPreferences.folderUri.first()
            if (uriString == null) {
                _uiState.value = FolderPickerUiState.NeedsFolder
            } else {
                validateFolderUri(uriString)
            }
        }
    }

    fun clearFolder() {
        viewModelScope.launch {
            appPreferences.clearFolderUri()
            _uiState.value = FolderPickerUiState.NeedsFolder
        }
    }

    private suspend fun validateFolderUri(uriString: String) {
        val uri = Uri.parse(uriString)
        val hasReadPermission = contentResolver.persistedUriPermissions.any {
            it.uri == uri && it.isReadPermission
        }

        if (!hasReadPermission) {
            appPreferences.clearFolderUri()
            _uiState.value = FolderPickerUiState.PermissionLost
            return
        }

        try {
            val folderName = folderRepository.getFolderName(uri)
            _uiState.value = FolderPickerUiState.Ready(folderName)
        } catch (_: SecurityException) {
            appPreferences.clearFolderUri()
            _uiState.value = FolderPickerUiState.PermissionLost
        } catch (_: FileNotFoundException) {
            appPreferences.clearFolderUri()
            _uiState.value = FolderPickerUiState.PermissionLost
        }
    }
}

class FolderPickerViewModelFactory(
    private val appPreferences: AppPreferences,
    private val contentResolver: ContentResolver,
) : ViewModelProvider.Factory {
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(FolderPickerViewModel::class.java)) {
            @Suppress("UNCHECKED_CAST")
            return FolderPickerViewModel(appPreferences, contentResolver) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class")
    }
}
