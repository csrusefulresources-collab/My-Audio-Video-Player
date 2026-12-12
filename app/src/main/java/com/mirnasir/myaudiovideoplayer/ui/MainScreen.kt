package com.mirnasir.myaudiovideoplayer.ui

import android.content.ContentUris
import android.graphics.Bitmap
import android.os.Build
import android.provider.MediaStore
import android.util.Size
import android.util.LruCache
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AudioFile
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.FastForward
import androidx.compose.material.icons.filled.FastRewind
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.VideoFile
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.Player
import com.mirnasir.myaudiovideoplayer.accessibility.Announcer
import com.mirnasir.myaudiovideoplayer.accessibility.Fmt
import com.mirnasir.myaudiovideoplayer.data.MediaEntry
import com.mirnasir.myaudiovideoplayer.data.MediaKind
import com.mirnasir.myaudiovideoplayer.player.PlayerController
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

private val thumbCache = LruCache<String, Bitmap>(60)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainScreen(
    vm: MainViewModel,
    onOpenSettings: () -> Unit,
    onOpenVideo: () -> Unit,
    onOpenEffects: () -> Unit,
    onOpenBrowser: () -> Unit,
    onRequestPermission: () -> Unit
) {
    val settings by vm.settings.collectAsStateWithLifecycle()
    val mediaItems by vm.visibleItems.collectAsStateWithLifecycle()
    val playback by vm.playback.collectAsStateWithLifecycle()
    val loading by vm.loading.collectAsStateWithLifecycle()
    val external by vm.externalEntry.collectAsStateWithLifecycle()
    val query by vm.query.collectAsStateWithLifecycle()
    val selectionMode by vm.selectionMode.collectAsStateWithLifecycle()
    val selected by vm.selected.collectAsStateWithLifecycle()
    val permitted by vm.hasPermission.collectAsStateWithLifecycle()
    val message by vm.message.collectAsStateWithLifecycle()

    var showManage by remember { mutableStateOf(false) }
    val searchFocus = remember { FocusRequester() }
    var searchTick by remember { mutableStateOf(0) }
    LaunchedEffect(searchTick) { if (searchTick > 0) runCatching { searchFocus.requestFocus() } }

    // Announce search results once typing pauses.
    LaunchedEffect(query, mediaItems.size) {
        if (query.isNotBlank()) {
            delay(700)
            Announcer.say(if (mediaItems.isEmpty()) "No results" else "${mediaItems.size} results")
        }
    }
    LaunchedEffect(message) {
        if (message != null) {
            delay(6000)
            vm.clearMessage()
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        if (selectionMode) "${selected.size} selected" else "My Audio Video Player",
                        modifier = Modifier.semantics { heading() }
                    )
                },
                actions = {
                    if (selectionMode) {
                        TextButton(onClick = { vm.selectAll() }) { Text("Select All") }
                        TextButton(onClick = { vm.requestDeleteSelected() }) { Text("Delete Selected") }
                        TextButton(onClick = { vm.clearSelection() }) { Text("Cancel") }
                    }
                }
            )
        },
        bottomBar = {
            Surface(tonalElevation = 3.dp, modifier = Modifier.navigationBarsPadding()) {
                BottomControlBar(
                    vm = vm,
                    onSearch = { searchTick++ },
                    onSettings = onOpenSettings,
                    onEffects = onOpenEffects,
                    onManage = { showManage = true },
                    searchEnabled = settings.searchEnabled
                )
            }
        }
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            if (settings.searchEnabled) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { vm.query.value = it },
                    label = { Text("Search files in this folder") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    trailingIcon = {
                        if (query.isNotEmpty()) {
                            IconButton(onClick = { vm.query.value = ""; Announcer.say("Search cleared") }) {
                                Icon(Icons.Default.Close, contentDescription = "Clear search")
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp).focusRequester(searchFocus)
                )
            }
            if (message != null) {
                Text(
                    message.orEmpty(),
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 4.dp)
                        .semantics { contentDescription = message.orEmpty() }
                )
            }
            if (playback.hasMedia) {
                NowPlayingPanel(vm, onOpenVideo)
            }
            if (external != null) {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Opened from another app", Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
                    TextButton(onClick = { vm.closeExternal() }) { Text("Show Folder Files") }
                }
            }
            Box(Modifier.weight(1f).fillMaxWidth()) {
                when {
                    loading && mediaItems.isEmpty() -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(Modifier.semantics { contentDescription = "Loading media files" })
                    }
                    settings.folder == null && external == null -> EmptyState(
                        "No folder selected. Open Settings, then Browse Folders and Files, to choose an audio or video folder.",
                        "Browse Folders and Files", onOpenBrowser
                    )
                    !permitted && settings.folder?.isTree == false && external == null -> EmptyState(
                        "Media access is needed to show the files in this folder.", "Allow Media Access", onRequestPermission
                    )
                    mediaItems.isEmpty() -> EmptyState(
                        if (query.isNotBlank()) "No files match your search."
                        else "No ${if (settings.folder?.kind == MediaKind.VIDEO) "video" else "audio"} files were found in this folder.",
                        null, {}
                    )
                    else -> LazyColumn(Modifier.fillMaxSize()) {
                        items(mediaItems, key = { it.id }) { entry ->
                            MediaRow(
                                entry = entry,
                                isCurrent = playback.currentId == entry.id,
                                isPlaying = playback.isPlaying,
                                selectionMode = selectionMode,
                                checked = entry.id in selected,
                                onClick = {
                                    if (selectionMode) vm.toggleSelect(entry.id) else vm.play(entry)
                                }
                            )
                        }
                    }
                }
            }
        }
    }

    if (showManage) {
        ManageDialog(vm, onDismiss = { showManage = false })
    }
}

@Composable
private fun EmptyState(text: String, buttonLabel: String?, onClick: () -> Unit) {
    Column(Modifier.fillMaxSize().padding(24.dp), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(text, style = MaterialTheme.typography.bodyLarge)
        if (buttonLabel != null) {
            Spacer(Modifier.size(16.dp))
            Button(onClick = onClick, modifier = Modifier.heightIn(min = 48.dp)) { Text(buttonLabel) }
        }
    }
}

@Composable
private fun BottomControlBar(
    vm: MainViewModel,
    onSearch: () -> Unit,
    onSettings: () -> Unit,
    onEffects: () -> Unit,
    onManage: () -> Unit,
    searchEnabled: Boolean
) {
    val playback by vm.playback.collectAsStateWithLifecycle()
    val settings by vm.settings.collectAsStateWithLifecycle()
    val playing = playback.isPlaying
    val interval = settings.seekIntervalSec

    // Order is fixed: Search, Previous, Rewind, Play/Pause, Forward, Next, Settings.
    Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        val w = Modifier.weight(1f)
        ControlButton(Icons.Default.Search, "Search", w, onClick = {
            if (searchEnabled) onSearch() else Announcer.say("Search is turned off in Settings")
        })
        ControlButton(
            Icons.Default.SkipPrevious, "Previous", w,
            longClickLabel = "Change repeat mode",
            onLongClick = { vm.cycleRepeat() },
            onClick = { PlayerController.previous() }
        )
        ControlButton(
            Icons.Default.FastRewind, "Rewind $interval seconds", w,
            longClickLabel = "Turn loop on or off",
            onLongClick = { PlayerController.toggleLoop() },
            onClick = { PlayerController.rewind() }
        )
        ControlButton(
            if (playing) Icons.Default.Pause else Icons.Default.PlayArrow,
            if (playing) "Pause" else "Play", w,
            longClickLabel = "Open media management menu",
            onLongClick = onManage,
            onClick = { vm.playPause() }
        )
        ControlButton(
            Icons.Default.FastForward, "Forward $interval seconds", w,
            longClickLabel = "Change playback speed",
            onLongClick = { PlayerController.cycleSpeed() },
            onClick = { PlayerController.forward() }
        )
        ControlButton(
            Icons.Default.SkipNext, "Next", w,
            longClickLabel = "Open audio effects",
            onLongClick = onEffects,
            onClick = { PlayerController.next() }
        )
        ControlButton(Icons.Default.Settings, "Settings", w, onClick = onSettings)
    }
}

@Composable
private fun NowPlayingPanel(vm: MainViewModel, onOpenVideo: () -> Unit) {
    val p by vm.playback.collectAsStateWithLifecycle()
    var dragging by remember { mutableStateOf(false) }
    var dragValue by remember { mutableStateOf(0f) }
    val duration = p.durationMs.coerceAtLeast(1L)
    val shown = if (dragging) dragValue else p.positionMs.toFloat().coerceIn(0f, duration.toFloat())
    Card(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp)) {
        Column(Modifier.padding(12.dp)) {
            Text(
                p.title,
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.semantics { contentDescription = "Now ${if (p.isPlaying) "playing" else "selected"}: ${p.title}" }
            )
            val repeat = PlayerController.repeatName(p.repeatMode)
            Text(
                "$repeat, speed ${PlayerController.formatSpeed(p.speed)}" + if (p.loopOn) ", loop on" else "",
                style = MaterialTheme.typography.bodyMedium
            )
            p.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            Slider(
                value = shown,
                onValueChange = { dragging = true; dragValue = it },
                onValueChangeFinished = { PlayerController.seekTo(dragValue.toLong()); dragging = false },
                valueRange = 0f..duration.toFloat(),
                modifier = Modifier.semantics {
                    contentDescription = "Seek bar"
                    stateDescription = "${Fmt.spoken(shown.toLong())} of ${Fmt.spoken(p.durationMs)}"
                }
            )
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(Fmt.duration(shown.toLong()), modifier = Modifier.semantics { contentDescription = "Current time ${Fmt.spoken(shown.toLong())}" })
                Text(Fmt.duration(p.durationMs), modifier = Modifier.semantics { contentDescription = "Total duration ${Fmt.spoken(p.durationMs)}" })
            }
            if (p.hasVideo) {
                OutlinedButton(onClick = onOpenVideo, modifier = Modifier.heightIn(min = 48.dp)) { Text("Open Video Screen") }
            }
        }
    }
}

@Composable
private fun MediaRow(
    entry: MediaEntry,
    isCurrent: Boolean,
    isPlaying: Boolean,
    selectionMode: Boolean,
    checked: Boolean,
    onClick: () -> Unit
) {
    val status = when {
        isCurrent && isPlaying -> "Now playing"
        isCurrent -> "Paused"
        else -> null
    }
    val details = buildList {
        add(if (entry.kind == MediaKind.AUDIO) "Audio" else "Video")
        add(if (entry.durationMs > 0) Fmt.duration(entry.durationMs) else "Unknown duration")
        add(Fmt.size(entry.sizeBytes))
        entry.artist?.let { add("Artist $it") }
        entry.album?.let { add("Album $it") }
    }.joinToString(", ")
    val bg = if (isCurrent) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 64.dp)
            .let {
                if (selectionMode) it.toggleable(value = checked, role = Role.Checkbox, onValueChange = { onClick() })
                else it.clickable(role = Role.Button, onClick = onClick)
            }
            .semantics(mergeDescendants = true) {
                if (status != null) stateDescription = status
            }
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (selectionMode) {
            Checkbox(checked = checked, onCheckedChange = null)
            Spacer(Modifier.width(8.dp))
        }
        Thumbnail(entry)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(entry.name, style = MaterialTheme.typography.titleMedium)
            Text(details, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (status != null) Text(status, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
        }
    }
}

@Composable
private fun Thumbnail(entry: MediaEntry) {
    val ctx = LocalContext.current
    val bitmap by produceState<Bitmap?>(initialValue = thumbCache.get(entry.id), entry.id) {
        if (entry.kind == MediaKind.VIDEO && value == null) {
            value = withContext(Dispatchers.IO) {
                try {
                    val bmp: Bitmap? = if (Build.VERSION.SDK_INT >= 29) {
                        ctx.contentResolver.loadThumbnail(entry.uri, Size(160, 120), null)
                    } else if (entry.isMediaStore) {
                        @Suppress("DEPRECATION")
                        MediaStore.Video.Thumbnails.getThumbnail(
                            ctx.contentResolver, ContentUris.parseId(entry.uri), MediaStore.Video.Thumbnails.MINI_KIND, null
                        )
                    } else null
                    bmp?.also { thumbCache.put(entry.id, it) }
                } catch (_: Throwable) { null }
            }
        }
    }
    val shape = RoundedCornerShape(6.dp)
    Box(Modifier.size(width = 64.dp, height = 48.dp), contentAlignment = Alignment.Center) {
        val bmp = bitmap
        if (bmp != null) {
            Image(bmp.asImageBitmap(), contentDescription = null, modifier = Modifier.fillMaxSize())
        } else {
            Icon(
                if (entry.kind == MediaKind.VIDEO) Icons.Default.VideoFile else Icons.Default.AudioFile,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(32.dp)
            )
        }
    }
}
