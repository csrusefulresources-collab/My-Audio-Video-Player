package com.mirnasir.myaudiovideoplayer.ui.player

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.mirnasir.myaudiovideoplayer.data.MediaItem
import com.mirnasir.myaudiovideoplayer.data.RepeatMode
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun MainPlayerScreen(
    viewModel: PlayerViewModel,
    onOpenSettings: () -> Unit,
    onOpenEffects: () -> Unit
) {
    val filteredList by viewModel.filteredList.collectAsState()
    val currentIndex by viewModel.currentIndex.collectAsState()
    val isPlaying by viewModel.isPlaying.collectAsState()
    val positionMs by viewModel.positionMs.collectAsState()
    val durationMs by viewModel.durationMs.collectAsState()
    val searchQuery by viewModel.searchQuery.collectAsState()
    val enableSearch by viewModel.enableSearch.collectAsState()
    val isLoading by viewModel.isLoading.collectAsState()
    val errorMessage by viewModel.errorMessage.collectAsState()
    val seekInterval by viewModel.seekIntervalSec.collectAsState()
    val repeatMode by viewModel.repeatMode.collectAsState()
    val playbackSpeed by viewModel.playbackSpeed.collectAsState()
    val loopEnabled by viewModel.loopEnabled.collectAsState()

    var showDeleteDialog by remember { mutableStateOf(false) }
    var showSpeedMenu by remember { mutableStateOf(false) }
    var showRepeatAnnounce by remember { mutableStateOf<String?>(null) }

    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    LaunchedEffect(errorMessage) {
        errorMessage?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.clearError()
        }
    }

    Scaffold(
        topBar = {
            if (enableSearch) {
                TopAppBar(
                    title = {
                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = { viewModel.setSearchQuery(it) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .semantics { contentDescription = "Search media files" },
                            placeholder = { Text("Search in current folder") },
                            singleLine = true,
                            trailingIcon = {
                                if (searchQuery.isNotEmpty()) {
                                    IconButton(onClick = { viewModel.setSearchQuery("") }) {
                                        Icon(Icons.Default.Clear, contentDescription = "Clear search")
                                    }
                                }
                            }
                        )
                    }
                )
            } else {
                TopAppBar(
                    title = { Text("My Audio Video Player") }
                )
            }
        },
        bottomBar = {
            PlayerBottomBar(
                isPlaying = isPlaying,
                onSearch = { /* search is in top bar when enabled */ },
                onPrevious = { viewModel.playPrevious() },
                onRewind = { viewModel.seekBy(-seekInterval) },
                onPlayPause = { viewModel.togglePlayPause() },
                onForward = { viewModel.seekBy(seekInterval) },
                onNext = { viewModel.playNext() },
                onSettings = onOpenSettings,
                onLongPrevious = {
                    viewModel.cycleRepeatMode()
                    showRepeatAnnounce = when (repeatMode) {
                        RepeatMode.OFF -> "Repeat Current"
                        RepeatMode.ONE -> "Repeat All"
                        RepeatMode.ALL -> "Repeat Off"
                    }
                },
                onLongRewind = { viewModel.toggleLoop() },
                onLongPlayPause = { showDeleteDialog = true },
                onLongForward = {
                    viewModel.cycleSpeed()
                    showSpeedMenu = true
                },
                onLongNext = onOpenEffects
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            // Now playing progress
            if (currentIndex >= 0 && filteredList.isNotEmpty()) {
                val current = filteredList.getOrNull(currentIndex)
                if (current != null) {
                    NowPlayingBar(
                        item = current,
                        positionMs = positionMs,
                        durationMs = durationMs,
                        isPlaying = isPlaying,
                        speed = playbackSpeed,
                        repeatMode = repeatMode,
                        loopEnabled = loopEnabled,
                        onSeek = { viewModel.seekTo(it) }
                    )
                }
            }

            if (isLoading) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            } else if (filteredList.isEmpty()) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(
                        "No media files found.\nOpen Settings → Browse Folders to select a folder.",
                        style = MaterialTheme.typography.bodyLarge,
                        modifier = Modifier.padding(24.dp)
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    itemsIndexed(filteredList, key = { _, item -> item.id }) { index, item ->
                        MediaListItem(
                            item = item,
                            isCurrent = index == currentIndex,
                            isPlaying = isPlaying && index == currentIndex,
                            onClick = { viewModel.playItem(index) }
                        )
                    }
                }
            }
        }
    }

    if (showDeleteDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteDialog = false },
            title = { Text("Media Management") },
            text = { Text("Delete current file? This cannot be undone.") },
            confirmButton = {
                TextButton(onClick = {
                    showDeleteDialog = false
                    viewModel.deleteCurrent { success ->
                        scope.launch {
                            snackbarHostState.showSnackbar(
                                if (success) "File deleted" else "Could not delete file"
                            )
                        }
                    }
                }) { Text("Delete") }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteDialog = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun NowPlayingBar(
    item: MediaItem,
    positionMs: Long,
    durationMs: Long,
    isPlaying: Boolean,
    speed: Float,
    repeatMode: RepeatMode,
    loopEnabled: Boolean,
    onSeek: (Long) -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(8.dp),
        shape = RoundedCornerShape(12.dp)
    ) {
        Column(Modifier = Modifier.padding(12.dp)) {
            Text(
                text = item.displayName,
                style = MaterialTheme.typography.titleMedium,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.semantics { contentDescription = "Now playing: ${item.displayName}" }
            )
            if (!item.artist.isNullOrBlank()) {
                Text(item.artist, style = MaterialTheme.typography.bodySmall)
            }
            Spacer(Modifier.height(8.dp))
            Slider(
                value = if (durationMs > 0) positionMs.toFloat() / durationMs else 0f,
                onValueChange = { onSeek((it * durationMs).toLong()) },
                modifier = Modifier
                    .fillMaxWidth()
                    .semantics { contentDescription = "Seek bar" }
            )
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(formatTime(positionMs), style = MaterialTheme.typography.labelSmall)
                Text(
                Text(
                    buildString {
                        append(formatTime(durationMs))
                        append(" • ")
                        append(speed)
                        append("x")
                        if (loopEnabled) append(" • Loop")
                        when (repeatMode) {
                            RepeatMode.ONE -> append(" • 1")
                            RepeatMode.ALL -> append(" • All")
                            else -> {}
                        }
                    },
                    style = MaterialTheme.typography.labelSmall
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun MediaListItem(
    item: MediaItem,
    isCurrent: Boolean,
    isPlaying: Boolean,
    onClick: () -> Unit
) {
    val bg = if (isCurrent) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .combinedClickable(onClick = onClick)
            .semantics {
                contentDescription = buildString {
                    append(item.displayName)
                    append(", ")
                    append(if (item.isVideo) "Video" else "Audio")
                    append(", Duration ${item.formattedDuration()}")
                    append(", Size ${item.formattedSize()}")
                    if (isPlaying) append(", Currently playing")
                }
            },
        colors = CardDefaults.cardColors(containerColor = bg)
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = if (item.isVideo) Icons.Default.VideoFile else Icons.Default.AudioFile,
                contentDescription = null,
                modifier = Modifier.size(40.dp)
            )
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = item.displayName,
                    style = MaterialTheme.typography.bodyLarge,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${item.formattedDuration()} • ${item.formattedSize()}" +
                            (item.artist?.let { " • $it" } ?: ""),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (isPlaying) {
                Icon(Icons.Default.Equalizer, contentDescription = "Playing", tint = MaterialTheme.colorScheme.primary)
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun PlayerBottomBar(
    isPlaying: Boolean,
    onSearch: () -> Unit,
    onPrevious: () -> Unit,
    onRewind: () -> Unit,
    onPlayPause: () -> Unit,
    onForward: () -> Unit,
    onNext: () -> Unit,
    onSettings: () -> Unit,
    onLongPrevious: () -> Unit,
    onLongRewind: () -> Unit,
    onLongPlayPause: () -> Unit,
    onLongForward: () -> Unit,
    onLongNext: () -> Unit
) {
    Surface(
        tonalElevation = 8.dp,
        shadowElevation = 8.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(vertical = 8.dp, horizontal = 4.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Order must be: Search, Previous, Rewind, Play/Pause, Forward, Next, Settings
            BottomIconButton(
                icon = Icons.Default.Search,
                contentDescription = "Search",
                onClick = onSearch,
                onLongClick = {}
            )
            BottomIconButton(
                icon = Icons.Default.SkipPrevious,
                contentDescription = "Previous track. Long press for repeat modes",
                onClick = onPrevious,
                onLongClick = onLongPrevious
            )
            BottomIconButton(
                icon = Icons.Default.Replay10,
                contentDescription = "Rewind. Long press for loop",
                onClick = onRewind,
                onLongClick = onLongRewind
            )
            FilledIconButton(
                onClick = onPlayPause,
                modifier = Modifier
                    .size(56.dp)
                    .semantics {
                        contentDescription = if (isPlaying) "Pause" else "Play"
                    }
            ) {
                Icon(
                    imageVector = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                    contentDescription = null,
                    modifier = Modifier.size(32.dp)
                )
            }
            BottomIconButton(
                icon = Icons.Default.Forward10,
                contentDescription = "Forward. Long press for playback speed",
                onClick = onForward,
                onLongClick = onLongForward
            )
            BottomIconButton(
                icon = Icons.Default.SkipNext,
                contentDescription = "Next track. Long press for audio effects",
                onClick = onNext,
                onLongClick = onLongNext
            )
            BottomIconButton(
                icon = Icons.Default.Settings,
                contentDescription = "Settings",
                onClick = onSettings,
                onLongClick = {}
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun BottomIconButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    onLongClick: () -> Unit
) {
    IconButton(
        onClick = onClick,
        modifier = Modifier
            .size(48.dp)
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick
            )
            .semantics { this.contentDescription = contentDescription }
    ) {
        Icon(icon, contentDescription = null)
    }
}

private fun formatTime(ms: Long): String {
    if (ms <= 0) return "0:00"
    val totalSec = ms / 1000
    val h = totalSec / 3600
    val m = (totalSec % 3600) / 60
    val s = totalSec % 60
    return if (h > 0) String.format("%d:%02d:%02d", h, m, s)
    else String.format("%d:%02d", m, s)
}
