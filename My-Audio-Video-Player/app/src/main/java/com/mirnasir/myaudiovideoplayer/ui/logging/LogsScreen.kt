package com.mirnasir.myaudiovideoplayer.ui.logging

import android.content.Intent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.mirnasir.myaudiovideoplayer.MyApplication
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LogsScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val app = context.applicationContext as MyApplication
    val logger = app.appLogger
    val scope = rememberCoroutineScope()

    val logs by logger.logs.collectAsState()
    var isLogging by remember { mutableStateOf(logger.isLoggingEnabled()) }
    var showClearConfirm by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        logger.loadLogs()
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Logs") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Go back")
                    }
                },
                actions = {
                    IconButton(
                        onClick = {
                            if (isLogging) {
                                logger.stopLogging()
                                isLogging = false
                            } else {
                                logger.startLogging()
                                isLogging = true
                            }
                        }
                    ) {
                        Icon(
                            if (isLogging) Icons.Default.Stop else Icons.Default.PlayArrow,
                            contentDescription = if (isLogging) "Stop Logging" else "Start Logging"
                        )
                    }
                    IconButton(onClick = {
                        val intent = logger.getShareIntent()
                        if (intent != null) {
                            context.startActivity(Intent.createChooser(intent, "Share Log"))
                        }
                    }) {
                        Icon(Icons.Default.Share, contentDescription = "Share Log")
                    }
                    IconButton(onClick = { showClearConfirm = true }) {
                        Icon(Icons.Default.Delete, contentDescription = "Clear Log")
                    }
                }
            )
        }
    ) { padding ->
        if (logs.isEmpty()) {
            Box(
                Modifier
                    .fillMaxSize()
                    .padding(padding),
                contentAlignment = Alignment.Center
            ) {
                Text("No logs yet. Start logging to capture events.")
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .padding(horizontal = 8.dp),
                contentPadding = PaddingValues(vertical = 8.dp)
            ) {
                items(logs.reversed()) { line ->
                    Text(
                        text = line,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 2.dp)
                            .semantics { contentDescription = line }
                    )
                    HorizontalDivider()
                }
            }
        }
    }

    if (showClearConfirm) {
        AlertDialog(
            onDismissRequest = { showClearConfirm = false },
            title = { Text("Clear Logs") },
            text = { Text("Are you sure you want to clear all logs?") },
            confirmButton = {
                TextButton(onClick = {
                    scope.launch {
                        logger.clearLogs()
                        showClearConfirm = false
                    }
                }) { Text("Clear") }
            },
            dismissButton = {
                TextButton(onClick = { showClearConfirm = false }) { Text("Cancel") }
            }
        )
    }
}
