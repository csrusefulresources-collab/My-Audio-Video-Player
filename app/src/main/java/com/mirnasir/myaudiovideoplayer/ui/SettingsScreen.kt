package com.mirnasir.myaudiovideoplayer.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mirnasir.myaudiovideoplayer.data.SortMode

@Composable
fun SettingsScreen(
    vm: MainViewModel,
    onBack: () -> Unit,
    onBrowse: () -> Unit,
    onPlaybackOptions: () -> Unit,
    onEffects: () -> Unit,
    onManage: () -> Unit,
    onLogs: () -> Unit,
    onAbout: () -> Unit,
    onRequestNotifications: () -> Unit,
    onRequestPermission: () -> Unit
) {
    val s by vm.settings.collectAsStateWithLifecycle()
    val allFiles by vm.hasAllFiles.collectAsStateWithLifecycle()
    var showSort by remember { mutableStateOf(false) }
    var showInterval by remember { mutableStateOf(false) }

    ScreenScaffold("Settings", onBack) { pad ->
        Column(Modifier.padding(pad).verticalScroll(rememberScrollState())) {
            NavRow("Browse Folders and Files", "Choose the audio or video folder shown on the main screen.", onBrowse)
            NavRow(
                "All Files Access",
                if (allFiles) "Allowed. You do not need to choose files one by one." else "Not allowed yet. Double tap to allow.",
                onRequestPermission
            )
            NavRow("Sort By", "Currently ${s.sortMode.label}.") { showSort = true }
            SwitchRow(
                "Background Playback",
                "Keep audio playing when the screen is off or the app is closed. Video always pauses in the background.",
                s.backgroundPlayback
            ) {
                vm.setBackground(it)
                if (it) onRequestNotifications()
            }
            SwitchRow(
                "Announce Playback Changes",
                "Speak the file name and Playing or Paused when playback changes. Off keeps your screen reader quiet.",
                s.announcePlayback
            ) { vm.setAnnouncePlayback(it) }
            NavRow("Set Rewind and Forward Interval", "Currently ${s.seekIntervalSec} seconds.") { showInterval = true }
            SwitchRow("Enable Search", "Show a search field on the main screen.", s.searchEnabled) { vm.setSearchEnabled(it) }
            NavRow("Playback Options", "Repeat mode, loop, A-B loop and playback speed.", onPlaybackOptions)
            NavRow("Audio Effects", "Equalizer, bass, reverb and more.", onEffects)
            NavRow("Media Management", "Delete files, select all, select multiple files.", onManage)
            NavRow("Logs", "View, share and clear diagnostic logs.", onLogs)
            NavRow("About", "Version, features and usage guide.", onAbout)
        }
    }

    if (showSort) {
        AlertDialog(
            onDismissRequest = { showSort = false },
            title = { Text("Sort By") },
            text = {
                Column {
                    SortMode.values().forEach { mode ->
                        RadioRow(mode.label, s.sortMode == mode) { vm.setSort(mode); showSort = false }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showSort = false }, modifier = Modifier.heightIn(min = 48.dp)) { Text("Cancel") } }
        )
    }
    if (showInterval) {
        IntervalDialog(s.seekIntervalSec, onDismiss = { showInterval = false }) { vm.setInterval(it); showInterval = false }
    }
}

@Composable
private fun IntervalDialog(current: Int, onDismiss: () -> Unit, onSave: (Int) -> Unit) {
    var text by remember { mutableStateOf(current.toString()) }
    val value = text.toIntOrNull()
    val valid = value != null && value in 1..600
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Rewind and Forward Interval") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it.filter { c -> c.isDigit() }.take(3) },
                    label = { Text("Interval in seconds (1 to 600)") },
                    singleLine = true,
                    isError = !valid,
                    supportingText = { if (!valid) Text("Enter a whole number from 1 to 600.") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth()
                )
                Text("Quick choices")
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(5, 10, 15, 30, 60).forEach { n ->
                        AssistChip(onClick = { text = n.toString() }, label = { Text("$n") })
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { if (valid) onSave(value!!) }, enabled = valid, modifier = Modifier.heightIn(min = 48.dp)) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = 48.dp)) { Text("Cancel") } }
    )
}
