package com.mirnasir.myaudiovideoplayer.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AudioFile
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.VideoFile
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mirnasir.myaudiovideoplayer.accessibility.Fmt
import com.mirnasir.myaudiovideoplayer.data.MediaKind

@Composable
fun BrowserScreen(
    vm: MainViewModel,
    onBack: () -> Unit,
    onPickTree: () -> Unit,
    onRequestPermission: () -> Unit,
    onSelected: () -> Unit
) {
    val path by vm.browserPath.collectAsStateWithLifecycle()
    val kind by vm.browserKind.collectAsStateWithLifecycle()
    val folders by vm.browserFolders.collectAsStateWithLifecycle()
    val files by vm.browserFiles.collectAsStateWithLifecycle()
    val loading by vm.browserLoading.collectAsStateWithLifecycle()
    val permitted by vm.hasPermission.collectAsStateWithLifecycle()

    LaunchedEffect(Unit) { vm.openBrowser() }
    LaunchedEffect(permitted) { if (permitted) vm.refreshBrowser() }

    ScreenScaffold("Browse Folders and Files", onBack) { pad ->
        Column(Modifier.padding(pad).fillMaxSize()) {
            if (!permitted) {
                Column(Modifier.padding(16.dp)) {
                    Text("Allow media access to browse your audio and video folders. You can also use the system folder picker without this permission.")
                    Button(onClick = onRequestPermission, modifier = Modifier.heightIn(min = 48.dp)) { Text("Allow Media Access") }
                }
            }
            Row(Modifier.padding(horizontal = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(selected = kind == MediaKind.AUDIO, onClick = { vm.setBrowserKind(MediaKind.AUDIO) }, label = { Text("Audio") })
                FilterChip(selected = kind == MediaKind.VIDEO, onClick = { vm.setBrowserKind(MediaKind.VIDEO) }, label = { Text("Video") })
            }
            Row(Modifier.padding(horizontal = 12.dp, vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = { vm.showRoot() }, modifier = Modifier.heightIn(min = 48.dp)) { Text("Show Root") }
                OutlinedButton(onClick = { vm.browserUp() }, enabled = path.isNotEmpty(), modifier = Modifier.heightIn(min = 48.dp)) { Text("Parent Folder") }
            }
            Row(Modifier.padding(horizontal = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = { if (vm.selectBrowserFolder()) onSelected() },
                    enabled = path.isNotEmpty(),
                    modifier = Modifier.heightIn(min = 48.dp)
                ) { Text("Select This Folder") }
                OutlinedButton(onClick = onPickTree, modifier = Modifier.heightIn(min = 48.dp)) { Text("System Folder Picker") }
            }
            Text(
                "Current folder: ${vm.displayName(path)}",
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(12.dp).semantics { heading() }
            )
            if (loading) Text("Loading...", modifier = Modifier.padding(horizontal = 12.dp))
            LazyColumn(Modifier.fillMaxSize()) {
                items(folders, key = { "d" + it.path }) { f ->
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .heightIn(min = 56.dp)
                            .clickable(role = Role.Button) { vm.browse(f.path) }
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Default.Folder, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Column(Modifier.padding(start = 12.dp)) {
                            Text("Folder ${f.name}", style = MaterialTheme.typography.titleMedium)
                            Text("${f.count} ${if (kind == MediaKind.AUDIO) "audio" else "video"} files inside", style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
                items(files, key = { "f" + it.id }) { e ->
                    Row(
                        Modifier.fillMaxWidth().heightIn(min = 56.dp).padding(horizontal = 16.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            if (e.kind == MediaKind.AUDIO) Icons.Default.AudioFile else Icons.Default.VideoFile,
                            contentDescription = null
                        )
                        Column(Modifier.padding(start = 12.dp)) {
                            Text(e.name, style = MaterialTheme.typography.bodyLarge)
                            Text("${Fmt.duration(e.durationMs)}, ${Fmt.size(e.sizeBytes)}", style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
                if (!loading && folders.isEmpty() && files.isEmpty()) {
                    item { Text("This folder has no ${if (kind == MediaKind.AUDIO) "audio" else "video"} files or subfolders.", modifier = Modifier.padding(16.dp)) }
                }
            }
        }
    }
}
