package com.mirnasir.myaudiovideoplayer.ui

import android.content.Intent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mirnasir.myaudiovideoplayer.accessibility.Announcer
import com.mirnasir.myaudiovideoplayer.logging.AppLogger
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun LogsScreen(vm: MainViewModel, onBack: () -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val settings by vm.settings.collectAsStateWithLifecycle()
    var text by remember { mutableStateOf("") }
    var showLog by remember { mutableStateOf(false) }
    var confirmClear by remember { mutableStateOf(false) }
    var reload by remember { mutableStateOf(0) }

    LaunchedEffect(reload, showLog) {
        if (showLog) {
            delay(150)
            text = withContext(Dispatchers.IO) { AppLogger.readRecent() }
        }
    }

    ScreenScaffold("Logs", onBack) { pad ->
        Column(Modifier.padding(pad).fillMaxSize().padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(if (settings.loggingEnabled) "Logging is on." else "Logging is off.")
            Button(onClick = { showLog = true; reload++ }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text("View Logs") }
            Button(onClick = { vm.setLogging(!settings.loggingEnabled) }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                Text(if (settings.loggingEnabled) "Stop Logging" else "Start Logging")
            }
            Button(onClick = {
                scope.launch {
                    val file = withContext(Dispatchers.IO) { AppLogger.exportForShare(ctx) }
                    if (file == null) {
                        Announcer.say("The log is empty. Nothing to share.")
                    } else {
                        val uri = FileProvider.getUriForFile(ctx, "${ctx.packageName}.fileprovider", file)
                        val send = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_STREAM, uri)
                            putExtra(Intent.EXTRA_SUBJECT, "My Audio Video Player log")
                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        }
                        ctx.startActivity(Intent.createChooser(send, "Share Log").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                    }
                }
            }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text("Share Log") }
            OutlinedButton(onClick = { confirmClear = true }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text("Clear Log") }

            if (showLog) {
                Text(
                    if (text.isBlank()) "The log is empty." else text,
                    fontFamily = FontFamily.Monospace,
                    modifier = Modifier.fillMaxWidth().weight(1f).verticalScroll(rememberScrollState())
                )
            }
        }
    }

    if (confirmClear) {
        AlertDialog(
            onDismissRequest = { confirmClear = false },
            title = { Text("Clear log?") },
            text = { Text("All saved log entries will be deleted.") },
            confirmButton = {
                TextButton(onClick = {
                    AppLogger.clear(); text = ""; confirmClear = false; Announcer.say("Log cleared")
                }, modifier = Modifier.heightIn(min = 48.dp)) { Text("Clear") }
            },
            dismissButton = { TextButton(onClick = { confirmClear = false }, modifier = Modifier.heightIn(min = 48.dp)) { Text("Cancel") } }
        )
    }
}
