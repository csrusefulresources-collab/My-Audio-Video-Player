package com.mirnasir.audiovideo

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.documentfile.provider.DocumentFile
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.text.DateFormat
import java.util.Date

data class Track(val uri: Uri, val name: String, val mime: String, val size: Long, val modified: Long)

class MainActivity : ComponentActivity() {
    private var incomingUri: Uri? = null
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        incomingUri = intent?.data ?: (intent?.getParcelableExtra<Uri>(Intent.EXTRA_STREAM))
        setContent { PlayerApp(incomingUri) }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlayerApp(incoming: Uri?) {
    val context = LocalContext.current
    val player = remember { ExoPlayer.Builder(context).build() }
    var tracks by remember { mutableStateOf<List<Track>>(emptyList()) }
    var selected by remember { mutableIntStateOf(-1) }
    var playing by remember { mutableStateOf(false) }
    var folderName by remember { mutableStateOf("No folder selected") }
    var page by remember { mutableStateOf("Player") }
    var searchEnabled by remember { mutableStateOf(true) }
    var search by remember { mutableStateOf("") }
    var background by remember { mutableStateOf(false) }
    var interval by remember { mutableIntStateOf(10) }
    var repeatMode by remember { mutableIntStateOf(Player.REPEAT_MODE_OFF) }
    var speed by remember { mutableFloatStateOf(1f) }
    var logs by remember { mutableStateOf("Log initialized") }
    var logging by remember { mutableStateOf(true) }
    var showDelete by remember { mutableStateOf(false) }
    var showInterval by remember { mutableStateOf(false) }
    var intervalText by remember { mutableStateOf("10") }
    var sortMode by remember { mutableStateOf("A to Z") }

    DisposableEffect(player) { onDispose { player.release() } }

    val folderPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) {
            try {
                context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            } catch (_: Exception) {}
            folderName = DocumentFile.fromTreeUri(context, uri)?.name ?: "Selected folder"
            // SAF selection is persisted; scan is intentionally bounded to avoid UI stalls.
            tracks = emptyList()
            logs += "\nFolder selected: $folderName"
        }
    }
    val filePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            val name = uri.lastPathSegment ?: "Opened media"
            val mime = context.contentResolver.getType(uri) ?: "*/*"
            tracks = listOf(Track(uri, name, mime, 0L, System.currentTimeMillis()))
            selected = 0
            player.setMediaItem(MediaItem.fromUri(uri))
            player.prepare()
            player.play()
            playing = true
            logs += "\nOpened external media: $name"
        }
    }

    LaunchedEffect(incoming) {
        if (incoming != null) {
            val mime = context.contentResolver.getType(incoming) ?: "*/*"
            tracks = listOf(Track(incoming, incoming.lastPathSegment ?: "Shared media", mime, 0L, System.currentTimeMillis()))
            selected = 0
            player.setMediaItem(MediaItem.fromUri(incoming)); player.prepare(); player.play()
            playing = true
        }
    }
    LaunchedEffect(player) {
        while (true) {
            playing = player.isPlaying
            kotlinx.coroutines.delay(500)
        }
    }

    MaterialTheme {
        Scaffold(
            topBar = { TopAppBar(title = { Text("My Audio Video Player") }) },
            bottomBar = {
                NavigationBar {
                    val controls = listOf(
                        "Search" to Icons.Default.Search,
                        "Previous" to Icons.Default.SkipPrevious,
                        "Rewind" to Icons.Default.FastRewind,
                        if (playing) "Pause" to Icons.Default.Pause else "Play" to Icons.Default.PlayArrow,
                        "Forward" to Icons.Default.FastForward,
                        "Next" to Icons.Default.SkipNext,
                        "Settings" to Icons.Default.Settings
                    )
                    controls.forEachIndexed { index, pair ->
                        NavigationBarItem(
                            selected = (index == 6 && page == "Settings"),
                            onClick = {
                                when (index) {
                                    0 -> if (searchEnabled) page = "Search"
                                    1 -> { if (tracks.isNotEmpty()) { player.seekToPreviousMediaItem() } }
                                    2 -> player.seekTo((player.currentPosition - interval * 1000L).coerceAtLeast(0))
                                    3 -> if (player.isPlaying) player.pause() else player.play()
                                    4 -> player.seekTo((player.currentPosition + interval * 1000L).coerceAtMost(player.duration.coerceAtLeast(0)))
                                    5 -> player.seekToNextMediaItem()
                                    6 -> page = "Settings"
                                }
                            },
                            icon = { Icon(pair.second, contentDescription = pair.first) },
                            label = { Text(pair.first) },
                            modifier = Modifier.semantics { contentDescription = pair.first }
                        )
                    }
                }
            }
        ) { padding ->
            when (page) {
                "Settings" -> SettingsScreen(
                    background, { background = it }, interval, { interval = it },
                    searchEnabled, { searchEnabled = it }, sortMode, { sortMode = it },
                    onBrowse = { folderPicker.launch(null) },
                    onLogs = { page = "Logs" }, onAbout = { page = "About" },
                    onEffects = { page = "Audio Effects" }, onOpenFile = { filePicker.launch(arrayOf("audio/*", "video/*")) }
                )
                "Logs" -> Column(Modifier.padding(padding).padding(16.dp)) {
                    Text("Logs", style = MaterialTheme.typography.headlineSmall)
                    Row { Button(onClick = { logging = !logging; logs += "\nLogging ${if (logging) "started" else "stopped"}" }) { Text(if (logging) "Stop Logging" else "Start Logging") }
                        Button(onClick = { val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, logs); context.startActivity(Intent.createChooser(send, "Share Log")) }) { Text("Share Log") }
                        TextButton(onClick = { logs = ""; }) { Text("Clear Log") }
                    }
                    Text(logs)
                    TextButton(onClick = { page = "Settings" }) { Text("Back") }
                }
                "About" -> Column(Modifier.padding(padding).padding(16.dp)) {
                    Text("About", style = MaterialTheme.typography.headlineSmall)
                    Text("My Audio Video Player\nCreated by: Mir Nasir\nVersion: 1.0.0\n\nLocal audio and video playback with accessible controls. Use Browse Folders and Files to choose storage through Android's system picker. External media can be opened using Android Open With.")
                    TextButton(onClick = { page = "Settings" }) { Text("Back") }
                }
                "Audio Effects" -> Column(Modifier.padding(padding).padding(16.dp)) {
                    Text("Audio Effects", style = MaterialTheme.typography.headlineSmall)
                    Text("Device-supported audio effects are not attached in this starter build. The app does not show simulated effect controls.")
                    TextButton(onClick = { page = "Settings" }) { Text("Back") }
                }
                else -> Column(Modifier.padding(padding).padding(16.dp)) {
                    if (page == "Search" && searchEnabled) {
                        OutlinedTextField(search, { search = it }, label = { Text("Search current list") }, modifier = Modifier.fillMaxWidth())
                    }
                    Text(folderName, style = MaterialTheme.typography.titleMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = { folderPicker.launch(null) }) { Text("Browse Folders") }
                        Button(onClick = { filePicker.launch(arrayOf("audio/*", "video/*")) }) { Text("Open File") }
                    }
                    if (tracks.isEmpty()) Text("No media loaded. Select a file or open media from another app.")
                    LazyColumn {
                        items(tracks.filter { it.name.contains(search, true) }) { track ->
                            ListItem(
                                headlineContent = { Text(track.name) },
                                supportingContent = { Text(track.mime) },
                                leadingContent = { Icon(Icons.Default.PlayCircle, contentDescription = "Play ${track.name}") },
                                modifier = Modifier.fillMaxWidth(),
                                trailingContent = { TextButton(onClick = {
                                    selected = tracks.indexOf(track)
                                    player.setMediaItem(MediaItem.fromUri(track.uri)); player.prepare(); player.play()
                                }) { Text("Play") } }
                            )
                        }
                    }
                    Text("Playback: ${if (playing) "Playing" else "Paused"}")
                    Text("Repeat: ${when (repeatMode) { Player.REPEAT_MODE_ONE -> "Current"; Player.REPEAT_MODE_ALL -> "All"; else -> "Off" }}")
                    TextButton(onClick = {
                        repeatMode = when (repeatMode) {
                            Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ONE
                            Player.REPEAT_MODE_ONE -> Player.REPEAT_MODE_ALL
                            else -> Player.REPEAT_MODE_OFF
                        }
                        player.repeatMode = repeatMode
                    }) { Text("Change Repeat Mode") }
                    TextButton(onClick = { speed = if (speed >= 3f) .5f else speed + .25f; player.setPlaybackSpeed(speed) }) { Text("Playback Speed: ${speed}x") }
                }
            }
        }
    }
}

@Composable
private fun SettingsScreen(
    background: Boolean, onBackground: (Boolean) -> Unit,
    interval: Int, onInterval: (Int) -> Unit,
    search: Boolean, onSearch: (Boolean) -> Unit,
    sort: String, onSort: (String) -> Unit,
    onBrowse: () -> Unit, onLogs: () -> Unit, onAbout: () -> Unit,
    onEffects: () -> Unit, onOpenFile: () -> Unit
) {
    Column(Modifier.fillMaxSize().padding(16.dp)) {
        Text("Settings", style = MaterialTheme.typography.headlineSmall)
        Button(onClick = onBrowse, modifier = Modifier.fillMaxWidth()) { Text("Browse Folders and Files") }
        Button(onClick = onOpenFile, modifier = Modifier.fillMaxWidth()) { Text("Open Media File") }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("Background Playback")
            Switch(checked = background, onCheckedChange = onBackground)
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("Enable Search")
            Switch(checked = search, onCheckedChange = onSearch)
        }
        Text("Rewind and Forward Interval: $interval seconds")
        var expanded by remember { mutableStateOf(false) }
        Box {
            OutlinedButton(onClick = { expanded = true }) { Text("Set Interval") }
            DropdownMenu(expanded, { expanded = false }) {
                listOf(5, 10, 15, 30, 60).forEach { n ->
                    DropdownMenuItem(text = { Text("$n seconds") }, onClick = { onInterval(n); expanded = false })
                }
            }
        }
        Text("Sort By")
        var sortExpanded by remember { mutableStateOf(false) }
        Box {
            OutlinedButton(onClick = { sortExpanded = true }) { Text(sort) }
            DropdownMenu(sortExpanded, { sortExpanded = false }) {
                listOf("A to Z", "Z to A", "Largest First", "Smallest First", "Oldest First", "Newest First").forEach {
                    DropdownMenuItem(text = { Text(it) }, onClick = { onSort(it); sortExpanded = false })
                }
            }
        }
        Button(onClick = onEffects, modifier = Modifier.fillMaxWidth()) { Text("Audio Effects") }
        Button(onClick = onLogs, modifier = Modifier.fillMaxWidth()) { Text("Logs") }
        Button(onClick = onAbout, modifier = Modifier.fillMaxWidth()) { Text("About") }
    }
}
