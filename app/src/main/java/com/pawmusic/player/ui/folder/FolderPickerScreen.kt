package com.pawmusic.player.ui.folder

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pawmusic.player.R
import com.pawmusic.player.data.saf.FolderPickerUris
import com.pawmusic.player.ui.components.PAwMusicHeader

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FolderPickerScreen(
    viewModel: FolderPickerViewModel,
    onNewFolderSelected: (Uri) -> Unit,
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val openFolderLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocumentTree(),
    ) { uri ->
        uri?.let { selectedUri ->
            viewModel.onFolderSelected(selectedUri) {
                onNewFolderSelected(selectedUri)
            }
        }
    }

    Scaffold(
        containerColor = Color(0xFF080808),
        topBar = {
            TopAppBar(
                title = {
                    PAwMusicHeader()
                },
                colors = androidx.compose.material3.TopAppBarDefaults.topAppBarColors(
                    containerColor = Color(0xFF080808),
                ),
            )
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            when (val state = uiState) {
                FolderPickerUiState.Restoring -> {
                    Box(modifier = Modifier.fillMaxSize())
                }

                FolderPickerUiState.Loading -> {
                    CircularProgressIndicator()
                }

                FolderPickerUiState.NeedsFolder -> {
                    Text(
                        text = stringResource(R.string.choose_folder_intro),
                        style = MaterialTheme.typography.bodyLarge,
                    )
                    Button(
                        onClick = {
                            openFolderLauncher.launch(FolderPickerUris.initialMusicUri())
                        },
                        modifier = Modifier.padding(top = 24.dp),
                    ) {
                        Text(stringResource(R.string.choose_folder))
                    }
                }

                is FolderPickerUiState.Ready -> {
                    Text(
                        text = stringResource(R.string.selected_folder),
                        style = MaterialTheme.typography.labelLarge,
                    )
                    Text(
                        text = state.folderName,
                        style = MaterialTheme.typography.headlineSmall,
                        modifier = Modifier.padding(top = 8.dp),
                    )
                    OutlinedButton(
                        onClick = {
                            openFolderLauncher.launch(FolderPickerUris.initialMusicUri())
                        },
                        modifier = Modifier.padding(top = 24.dp),
                    ) {
                        Text(stringResource(R.string.change_folder))
                    }
                }

                FolderPickerUiState.PermissionLost -> {
                    Text(
                        text = stringResource(R.string.permission_lost),
                        style = MaterialTheme.typography.bodyLarge,
                    )
                    Button(
                        onClick = {
                            openFolderLauncher.launch(FolderPickerUris.initialMusicUri())
                        },
                        modifier = Modifier.padding(top = 24.dp),
                    ) {
                        Text(stringResource(R.string.choose_folder_again))
                    }
                }

                FolderPickerUiState.Error -> {
                    Text(
                        text = stringResource(R.string.folder_error),
                        style = MaterialTheme.typography.bodyLarge,
                    )
                    Button(
                        onClick = {
                            openFolderLauncher.launch(FolderPickerUris.initialMusicUri())
                        },
                        modifier = Modifier.padding(top = 24.dp),
                    ) {
                        Text(stringResource(R.string.try_again))
                    }
                }
            }
        }
    }
}
