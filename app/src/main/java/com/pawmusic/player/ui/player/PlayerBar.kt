package com.pawmusic.player.ui.player

import androidx.compose.foundation.clickable
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.PlaylistAdd
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PlaylistRemove
import androidx.compose.material.icons.filled.RepeatOne
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.SecureFlagPolicy
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.pawmusic.player.R
import com.pawmusic.player.data.model.Playlist
import com.pawmusic.player.data.model.Song
import com.pawmusic.player.player.PlaybackUiState
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlayerBar(viewModel: PlayerViewModel) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    var expanded by remember { mutableStateOf(false) }
    var contentVisible by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val screenHeight = LocalConfiguration.current.screenHeightDp.dp

    fun dismissSheet() {
        scope.launch {
            contentVisible = false
            delay(ANIMATION_DURATION_MS.toLong())
            expanded = false
        }
    }

    CompositionLocalProvider(
        LocalContentColor provides MaterialTheme.colorScheme.onSurface,
    ) {
        BackHandler(enabled = expanded) {
            dismissSheet()
        }

        AnimatedVisibility(
            visible = uiState.hasStartedPlayback && !expanded,
            enter = slideInVertically(
                animationSpec = tween(ANIMATION_DURATION_MS),
                initialOffsetY = { it / 2 },
            ) + fadeIn(animationSpec = tween(ANIMATION_DURATION_MS)),
            exit = slideOutVertically(
                animationSpec = tween(ANIMATION_DURATION_MS),
                targetOffsetY = { it / 2 },
            ) + fadeOut(animationSpec = tween(ANIMATION_DURATION_MS)),
        ) {
            MiniPlayer(
                uiState = uiState,
                viewModel = viewModel,
                onExpand = { expanded = true },
            )
        }

        if (expanded) {
            LaunchedEffect(Unit) {
                contentVisible = true
            }

            Dialog(
                onDismissRequest = {
                    dismissSheet()
                },
                properties = DialogProperties(
                    dismissOnBackPress = true,
                    dismissOnClickOutside = true,
                    securePolicy = SecureFlagPolicy.Inherit,
                    usePlatformDefaultWidth = false,
                    decorFitsSystemWindows = false,
                    windowTitle = "PAwMusic",
                ),
            ) {
                Box(modifier = Modifier.fillMaxSize()) {
                    AnimatedVisibility(
                        visible = contentVisible,
                        enter = slideInVertically(
                            animationSpec = tween(ANIMATION_DURATION_MS),
                            initialOffsetY = { it },
                        ),
                        exit = slideOutVertically(
                            animationSpec = tween(ANIMATION_DURATION_MS),
                            targetOffsetY = { it },
                        ),
                        modifier = Modifier.align(Alignment.BottomCenter),
                    ) {
                        Surface(
                            color = Color.Transparent,
                            shape = RoundedCornerShape(
                                topStart = 24.dp,
                                topEnd = 24.dp,
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(screenHeight * 0.75f),
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .drawBehind {
                                        drawRect(Color(0xFF15121A))
                                    },
                            ) {
                                ExpandedPlayer(
                                    uiState = uiState,
                                    viewModel = viewModel,
                                    onCollapse = {
                                        dismissSheet()
                                    },
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MiniPlayer(
    uiState: PlaybackUiState,
    viewModel: PlayerViewModel,
    onExpand: () -> Unit,
) {
    val density = LocalDensity.current
    var dragDistance by remember { mutableFloatStateOf(0f) }
    val dragThreshold = with(density) { 48.dp.toPx() }
    val miniPlayerShape = RoundedCornerShape(24.dp)

    Surface(
        onClick = onExpand,
        color = Color(0xFF27232F).copy(alpha = 0.82f),
        tonalElevation = 0.dp,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp)
            .padding(bottom = 12.dp)
            .border(
                width = 1.dp,
                color = Color.White.copy(alpha = 0.12f),
                shape = miniPlayerShape,
            )
            .draggable(
                orientation = Orientation.Vertical,
                state = rememberDraggableState { dragAmount ->
                    dragDistance += dragAmount
                },
                onDragStopped = {
                    if (dragDistance < -dragThreshold) {
                        onExpand()
                    }
                    dragDistance = 0f
                },
            ),
        shape = miniPlayerShape,
        shadowElevation = 12.dp,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            AsyncImage(
                model = uiState.artworkUri,
                placeholder = painterResource(R.drawable.ic_album_placeholder),
                error = painterResource(R.drawable.ic_album_placeholder),
                contentDescription = stringResource(R.string.album_art, uiState.title.orEmpty()),
                modifier = Modifier
                    .size(56.dp)
                    .clip(RoundedCornerShape(12.dp)),
                contentScale = ContentScale.Crop,
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = uiState.title ?: stringResource(R.string.no_song_selected),
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                )
                Text(
                    text = uiState.artist ?: stringResource(R.string.unknown_artist),
                    style = MaterialTheme.typography.bodyMedium,
                    maxLines = 1,
                )
            }
            IconButton(onClick = viewModel::previous) {
                Icon(
                    imageVector = Icons.Filled.SkipPrevious,
                    contentDescription = stringResource(R.string.previous),
                )
            }
            IconButton(onClick = viewModel::togglePlayPause) {
                Icon(
                    imageVector = if (uiState.isPlaying) {
                        Icons.Filled.Pause
                    } else {
                        Icons.Filled.PlayArrow
                    },
                    contentDescription = stringResource(
                        if (uiState.isPlaying) R.string.pause else R.string.play,
                    ),
                )
            }
            IconButton(onClick = viewModel::next) {
                Icon(
                    imageVector = Icons.Filled.SkipNext,
                    contentDescription = stringResource(R.string.next),
                )
            }
        }
    }
}

@Composable
private fun ExpandedPlayer(
    uiState: PlaybackUiState,
    viewModel: PlayerViewModel,
    onCollapse: () -> Unit,
) {
    val playlists by viewModel.playlists.collectAsStateWithLifecycle()
    val librarySongs by viewModel.librarySongs.collectAsStateWithLifecycle()
    val activePlaylistId by viewModel.activePlaylistId.collectAsStateWithLifecycle()
    val durationMs = uiState.durationMs.coerceAtLeast(1L)
    val positionMs = uiState.positionMs.coerceIn(0L, durationMs)
    val density = LocalDensity.current
    val collapseThresholdPx = with(density) { 72.dp.toPx() }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 24.dp, vertical = 12.dp)
            .pointerInput(onCollapse) {
                var dragDistance = 0f
                detectVerticalDragGestures(
                    onVerticalDrag = { _, dragAmount ->
                        dragDistance += dragAmount
                    },
                    onDragEnd = {
                        if (dragDistance > collapseThresholdPx) {
                            onCollapse()
                        }
                        dragDistance = 0f
                    },
                    onDragCancel = {
                        dragDistance = 0f
                    },
                )
            },
    ) {
        val thumbnailSize = minOf(280.dp, maxHeight * 0.32f)

        Column(
            modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceEvenly,
        ) {
            Surface(
                modifier = Modifier
                    .size(width = 36.dp, height = 4.dp)
                    .clickable(onClick = onCollapse),
                shape = RoundedCornerShape(2.dp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            ) {}

            AsyncImage(
                model = uiState.artworkUri,
                placeholder = painterResource(R.drawable.ic_album_placeholder),
                error = painterResource(R.drawable.ic_album_placeholder),
                contentDescription = stringResource(R.string.album_art, uiState.title.orEmpty()),
                modifier = Modifier
                    .padding(top = 20.dp)
                    .size(thumbnailSize)
                    .clip(RoundedCornerShape(24.dp)),
                contentScale = ContentScale.Crop,
            )

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.padding(top = 18.dp),
            ) {
                Text(
                    text = uiState.title ?: stringResource(R.string.no_song_selected),
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    maxLines = 2,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth(),
                )
                Text(
                    text = uiState.artist ?: stringResource(R.string.unknown_artist),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp),
                )
            }

            if (uiState.hasError) {
                Text(
                    text = stringResource(R.string.playback_error),
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.labelMedium,
                )
            }

            Column(
                modifier = Modifier.fillMaxWidth(),
            ) {
                Slider(
                    value = positionMs.toFloat(),
                    onValueChange = { value ->
                        viewModel.seekTo(value.toLong())
                    },
                    valueRange = 0f..durationMs.toFloat(),
                    enabled = uiState.isReady,
                    colors = SliderDefaults.colors(
                        thumbColor = PLAYER_ACCENT,
                        activeTrackColor = PLAYER_ACCENT,
                        inactiveTrackColor = MaterialTheme.colorScheme.surfaceVariant,
                    ),
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = formatDuration(positionMs),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    Text(
                        text = formatDuration(uiState.durationMs),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            }

            Row(
                modifier = Modifier.padding(top = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(64.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                PlayerPlaylistAction(
                    uiState = uiState,
                    playlists = playlists,
                    songs = librarySongs,
                    activePlaylistId = activePlaylistId,
                    viewModel = viewModel,
                )
                SecondaryPlayerAction(
                    label = stringResource(R.string.repeat_current),
                    selected = uiState.repeatCurrentEnabled,
                    enabled = uiState.isReady,
                    icon = Icons.Filled.RepeatOne,
                    onClick = viewModel::toggleRepeatCurrent,
                )
            }

            Row(
                modifier = Modifier
                    .padding(top = 12.dp)
                    .offset(y = (-10).dp),
                horizontalArrangement = Arrangement.spacedBy(36.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(
                    onClick = viewModel::previous,
                    enabled = uiState.isReady,
                    modifier = Modifier.size(56.dp),
                ) {
                    Icon(
                        imageVector = Icons.Filled.SkipPrevious,
                        contentDescription = stringResource(R.string.previous),
                        modifier = Modifier.size(32.dp),
                    )
                }

                Surface(
                    onClick = viewModel::togglePlayPause,
                    enabled = uiState.isReady,
                    shape = RoundedCornerShape(50),
                    color = PLAYER_ACCENT,
                    modifier = Modifier.size(width = 84.dp, height = 52.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = if (uiState.isPlaying) {
                                Icons.Filled.Pause
                            } else {
                                Icons.Filled.PlayArrow
                            },
                            contentDescription = stringResource(
                                if (uiState.isPlaying) R.string.pause else R.string.play,
                            ),
                            tint = Color.White,
                            modifier = Modifier.size(34.dp),
                        )
                    }
                }

                IconButton(
                    onClick = viewModel::next,
                    enabled = uiState.isReady,
                    modifier = Modifier.size(56.dp),
                ) {
                    Icon(
                        imageVector = Icons.Filled.SkipNext,
                        contentDescription = stringResource(R.string.next),
                        modifier = Modifier.size(32.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun PlayerPlaylistAction(
    uiState: PlaybackUiState,
    playlists: List<Playlist>,
    songs: List<Song>,
    activePlaylistId: String?,
    viewModel: PlayerViewModel,
) {
    val currentSong = songs.firstOrNull { it.id == uiState.currentSongId }
    val songUri = currentSong?.uri?.toString()
    val activePlaylist = playlists.firstOrNull { it.id == activePlaylistId }
    val isInAnyPlaylist = songUri != null &&
        playlists.any { songUri in it.songUris }
    var showPlaylistPicker by remember { mutableStateOf(false) }
    var pendingRemoval by remember { mutableStateOf<PlaylistSongRemoval?>(null) }

    IconButton(
        onClick = {
            val activeMembership = activePlaylist?.takeIf {
                songUri != null && songUri in it.songUris
            }
            if (activeMembership != null && currentSong != null) {
                pendingRemoval = PlaylistSongRemoval(activeMembership, currentSong)
            } else {
                showPlaylistPicker = true
            }
        },
        enabled = uiState.isReady && currentSong != null,
        modifier = Modifier.size(48.dp),
    ) {
        Icon(
            imageVector = if (isInAnyPlaylist) {
                Icons.Filled.PlaylistRemove
            } else {
                Icons.AutoMirrored.Filled.PlaylistAdd
            },
            contentDescription = stringResource(
                if (isInAnyPlaylist) {
                    R.string.remove_from_playlist
                } else {
                    R.string.add_to_playlist
                },
            ),
            tint = if (isInAnyPlaylist) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            },
            modifier = Modifier.size(26.dp),
        )
    }

    if (showPlaylistPicker && currentSong != null && songUri != null) {
        AlertDialog(
            onDismissRequest = { showPlaylistPicker = false },
            title = { Text(stringResource(R.string.choose_playlist)) },
            text = {
                if (playlists.isEmpty()) {
                    Text(stringResource(R.string.no_playlists))
                } else {
                    LazyColumn(modifier = Modifier.heightIn(max = 320.dp)) {
                        items(playlists, key = Playlist::id) { playlist ->
                            val isInPlaylist = songUri in playlist.songUris
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = playlist.name,
                                    modifier = Modifier.weight(1f),
                                    style = MaterialTheme.typography.bodyLarge,
                                )
                                TextButton(
                                    onClick = {
                                        if (isInPlaylist) {
                                            pendingRemoval = PlaylistSongRemoval(
                                                playlist,
                                                currentSong,
                                            )
                                        } else {
                                            viewModel.addSongToPlaylist(
                                                playlist.id,
                                                songUri,
                                            )
                                        }
                                    },
                                ) {
                                    Text(
                                        stringResource(
                                            if (isInPlaylist) R.string.remove else R.string.add,
                                        ),
                                    )
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showPlaylistPicker = false }) {
                    Text(stringResource(R.string.done))
                }
            },
        )
    }

    pendingRemoval?.let { removal ->
        AlertDialog(
            onDismissRequest = { pendingRemoval = null },
            title = { Text(stringResource(R.string.remove_from_playlist)) },
            text = {
                Text(
                    stringResource(
                        R.string.remove_song_from_playlist_confirmation,
                        removal.song.title,
                        removal.playlist.name,
                    ),
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.removeSongFromPlaylist(
                            removal.playlist.id,
                            removal.song.uri.toString(),
                        )
                        pendingRemoval = null
                    },
                ) {
                    Text(stringResource(R.string.remove))
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingRemoval = null }) {
                    Text(stringResource(R.string.cancel))
                }
            },
        )
    }
}

private data class PlaylistSongRemoval(
    val playlist: Playlist,
    val song: Song,
)


@Composable
private fun SecondaryPlayerAction(
    label: String,
    selected: Boolean,
    enabled: Boolean,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    onClick: () -> Unit,
) {
    IconButton(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier.size(48.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = if (selected) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            },
            modifier = Modifier.size(26.dp),
        )
    }
}



private fun formatDuration(durationMs: Long): String {
    val totalSeconds = durationMs / 1000L
    val minutes = totalSeconds / 60L
    val seconds = totalSeconds % 60L
    return "%d:%02d".format(minutes, seconds)
}

private const val ANIMATION_DURATION_MS = 260
private val PLAYER_ACCENT = Color(0xFFA855F7)
