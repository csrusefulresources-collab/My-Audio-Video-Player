package com.mirnasir.myaudiovideoplayer.ui

import androidx.activity.compose.BackHandler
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
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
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
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mirnasir.myaudiovideoplayer.data.MediaKind

/** Step 1: choose Audio or Video. */
@Composable
fun BrowserCategoryScreen(vm: MainViewModel, onBack: () -> Unit, onOpen: () -> Unit) {
    ScreenScaffold("Browse Folders and Files", onBack) { pad ->
        Column(Modifier.padding(pad).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Choose what you want to browse. Only folders that contain that kind of file are listed.")
            Button(
                onClick = { vm.startBrowse(MediaKind.AUDIO); onOpen() },
                modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)
            ) { Text("Audio") }
            Button(
                onClick = { vm.startBrowse(MediaKind.VIDEO); onOpen() },
                modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)
            ) { Text("Video") }
        }
    }
}

/**
 * Step 2: folders only. Tap a folder name to open it. Tick the check box next to a folder
 * to use it on the main screen.
 */
@Composable
fun BrowserFoldersScreen(
    vm: MainViewModel,
    onBack: () -> Unit,
    onPickTree: () -> Unit,
    onRequestPermission: () -> Unit,
    onSelected: () -> Unit
) {
    val path by vm.browserPath.collectAsStateWithLifecycle()
    val kind by vm.browserKind.collectAsStateWithLifecycle()
    val folders by vm.browserFolders.collectAsStateWithLifecycle()
    val loading by vm.browserLoading.collectAsStateWithLifecycle()
    val permitted by vm.hasPermission.collectAsStateWithLifecycle()
    val allFiles by vm.hasAllFiles.collectAsStateWithLifecycle()
    val settings by vm.settings.collectAsStateWithLifecycle()
    val kindName = if (kind == MediaKind.AUDIO) "audio" else "video"

    LaunchedEffect(permitted, allFiles) { vm.refreshBrowser() }
    BackHandler { if (path.isNotEmpty()) vm.browserUp() else onBack() }

    ScreenScaffold(if (kind == MediaKind.AUDIO) "Audio Folders" else "Video Folders", { if (path.isNotEmpty()) vm.browserUp() else onBack() }) { pad ->
        Column(Modifier.padding(pad).fillMaxSize()) {
            if (!allFiles) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Allow All Files Access once, so you never have to pick files one by one.")
                    Button(onClick = onRequestPermission, modifier = Modifier.heightIn(min = 48.dp)) { Text("Allow All Files Access") }
                }
            }
            Row(Modifier.padding(horizontal = 12.dp, vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = { vm.showRoot() }, modifier = Modifier.heightIn(min = 48.dp)) { Text("Show Root") }
                OutlinedButton(onClick = { vm.browserUp() }, enabled = path.isNotEmpty(), modifier = Modifier.heightIn(min = 48.dp)) { Text("Parent Folder") }
                OutlinedButton(onClick = onPickTree, modifier = Modifier.heightIn(min = 48.dp)) { Text("System Picker") }
            }
            if (path.isNotEmpty()) {
                Button(
                    onClick = { if (vm.selectBrowserFolder()) onSelected() },
                    modifier = Modifier.padding(horizontal = 12.dp).heightIn(min = 48.dp)
                ) { Text("Select Current Folder: ${vm.displayName(path)}") }
            }
            Text(
                "In: ${vm.displayName(path)}",
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(12.dp).semantics { heading() }
            )
            if (loading) Text("Loading...", modifier = Modifier.padding(horizontal = 12.dp))
            LazyColumn(Modifier.fillMaxSize()) {
                items(folders, key = { it.path }) { f ->
                    val selectedHere = settings.folder?.let { !it.isTree && it.value == f.path && it.kind == kind } == true
                    Row(Modifier.fillMaxWidth().heightIn(min = 56.dp), verticalAlignment = Alignment.CenterVertically) {
                        Row(
                            Modifier
                                .weight(1f)
                                .heightIn(min = 56.dp)
                                .clickable(role = Role.Button, onClickLabel = "Open folder") { vm.browse(f.path) }
                                .padding(horizontal = 16.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Default.Folder, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Column(Modifier.padding(start = 12.dp)) {
                                Text(f.name, style = MaterialTheme.typography.titleMedium)
                                Text("${f.count} $kindName files inside", style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                        Checkbox(
                            checked = selectedHere,
                            onCheckedChange = { if (it && vm.selectFolder(f.path)) onSelected() },
                            modifier = Modifier.semantics { contentDescription = "Select ${f.name} as $kindName folder" }
                        )
                    }
                }
                if (!loading && folders.isEmpty()) {
                    item { Text("No folders with $kindName files here.", modifier = Modifier.padding(16.dp)) }
                }
            }
        }
    }
}
