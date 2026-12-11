package com.mirnasir.myaudiovideoplayer.ui.browser

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.mirnasir.myaudiovideoplayer.MyApplication
import com.mirnasir.myaudiovideoplayer.ui.player.PlayerViewModel
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FolderBrowserScreen(
    viewModel: PlayerViewModel,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val app = context.applicationContext as MyApplication
    val prefs = app.preferencesRepository
    val logger = app.appLogger
    val scope = rememberCoroutineScope()

    val openDocumentTree = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { uri: Uri? ->
        if (uri != null) {
            try {
                val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or
                        Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION
                context.contentResolver.takePersistableUriPermission(uri, flags)
                scope.launch {
                    prefs.setSelectedFolderUri(uri.toString())
                    logger.log("Browser", "Folder selected: $uri")
                }
                onBack()
            } catch (e: Exception) {
                logger.log("Browser", "Failed to persist permission", e)
            }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Browse Folders and Files") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Go back")
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(16.dp)
        ) {
            Text(
                "Select a folder that contains your audio or video files. " +
                        "The app uses Android Storage Access Framework and does not require broad storage permissions.",
                style = MaterialTheme.typography.bodyMedium
            )
            Spacer(Modifier.height(24.dp))

            Button(
                onClick = { openDocumentTree.launch(null) },
                modifier = Modifier
                    .fillMaxWidth()
                    .semantics { contentDescription = "Select folder using system file picker" }
            ) {
                Icon(Icons.Default.FolderOpen, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Select Folder")
            }

            Spacer(Modifier.height(16.dp))

            OutlinedButton(
                onClick = {
                    // Clear selection → fall back to MediaStore
                    scope.launch {
                        prefs.setSelectedFolderUri(null)
                        logger.log("Browser", "Cleared folder selection, using MediaStore")
                        onBack()
                    }
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Use Device Media Library (MediaStore)")
            }

            Spacer(Modifier.height(24.dp))

            Text(
                "Tips:\n" +
                        "• After selecting a folder, return to the main screen to see its media.\n" +
                        "• Use Settings → Media Category to show only audio or only video.\n" +
                        "• Sorting options are also available in Settings.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
