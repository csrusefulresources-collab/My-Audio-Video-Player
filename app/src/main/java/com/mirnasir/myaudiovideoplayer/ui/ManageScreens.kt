package com.mirnasir.myaudiovideoplayer.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle

/** Media management menu opened by long-pressing Play/Pause. */
@Composable
fun ManageDialog(vm: MainViewModel, onDismiss: () -> Unit, onSelectionStarted: () -> Unit = {}) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Media Management") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                ManageAction("Delete Current File") { onDismiss(); vm.requestDeleteCurrent() }
                ManageAction("Select All") { onDismiss(); vm.selectAll(); onSelectionStarted() }
                ManageAction("Select Multiple Files") { onDismiss(); vm.startSelection(); onSelectionStarted() }
                ManageAction("Delete Selected Files") { onDismiss(); vm.requestDeleteSelected() }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = 48.dp)) { Text("Cancel") } }
    )
}

@Composable
private fun ManageAction(label: String, onClick: () -> Unit) {
    TextButton(onClick = onClick, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
        Text(label, modifier = Modifier.fillMaxWidth())
    }
}

/** Confirmation shown before any file is deleted. */
@Composable
fun DeleteConfirmDialog(vm: MainViewModel) {
    val pending by vm.pendingDelete.collectAsStateWithLifecycle()
    val list = pending ?: return
    val what = if (list.size == 1) "\"${list[0].name}\"" else "${list.size} files"
    AlertDialog(
        onDismissRequest = { vm.cancelDelete() },
        title = { Text("Delete files?") },
        text = { Text("Delete $what permanently? This cannot be undone.") },
        confirmButton = { TextButton(onClick = { vm.confirmDelete() }, modifier = Modifier.heightIn(min = 48.dp)) { Text("Delete") } },
        dismissButton = { TextButton(onClick = { vm.cancelDelete() }, modifier = Modifier.heightIn(min = 48.dp)) { Text("Cancel") } }
    )
}

/** Same actions as the long-press menu, reachable from Settings for screen-reader users. */
@Composable
fun ManagementScreen(vm: MainViewModel, onBack: () -> Unit, onDone: () -> Unit) {
    ScreenScaffold("Media Management", onBack) { pad ->
        Column(Modifier.padding(pad).verticalScroll(rememberScrollState())) {
            Text(
                "These actions work on the files shown on the main screen. Deleting always asks for confirmation.",
                modifier = Modifier.padding(16.dp)
            )
            NavRow("Delete Current File", "Deletes the file that is playing or selected.") { vm.requestDeleteCurrent(); onDone() }
            NavRow("Select All", "Selects every file in the list.") { vm.selectAll(); onDone() }
            NavRow("Select Multiple Files", "Turns on selection mode so you can pick files.") { vm.startSelection(); onDone() }
            NavRow("Delete Selected Files", "Deletes the files you selected.") { vm.requestDeleteSelected(); onDone() }
            NavRow("Cancel", "Go back without changes.") { onBack() }
        }
    }
}
