package com.mirnasir.myaudiovideoplayer.ui.settings

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.mirnasir.myaudiovideoplayer.MyApplication
import com.mirnasir.myaudiovideoplayer.data.MediaCategory
import com.mirnasir.myaudiovideoplayer.data.SortOption
import com.mirnasir.myaudiovideoplayer.ui.player.PlayerViewModel
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    viewModel: PlayerViewModel,
    onBack: () -> Unit,
    onBrowseFolders: () -> Unit,
    onOpenLogs: () -> Unit,
    onOpenAbout: () -> Unit
) {
    val context = LocalContext.current
    val app = context.applicationContext as MyApplication
    val prefs = app.preferencesRepository
    val scope = rememberCoroutineScope()

    val backgroundPlayback by viewModel.backgroundPlayback.collectAsState()
    val seekInterval by viewModel.seekIntervalSec.collectAsState()
    val enableSearch by viewModel.enableSearch.collectAsState()
    val sortOption by viewModel.sortOption.collectAsState()
    val mediaCategory by viewModel.mediaCategory.collectAsState()

    var showSeekDialog by remember { mutableStateOf(false) }
    var seekInput by remember { mutableStateOf(seekInterval.toString()) }
    var showSortMenu by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Settings") },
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
                .verticalScroll(rememberScrollState())
        ) {
            // Browse Folders
            SettingsItem(
                icon = Icons.Default.Folder,
                title = "Browse Folders and Files",
                subtitle = "Select audio or video folder",
                onClick = onBrowseFolders
            )

            HorizontalDivider()

            // Background Playback
            SettingsSwitchItem(
                icon = Icons.Default.NotificationsActive,
                title = "Background Playback",
                subtitle = if (backgroundPlayback) "On – continues when screen is off" else "Off",
                checked = backgroundPlayback,
                onCheckedChange = { enabled ->
                    scope.launch { prefs.setBackgroundPlayback(enabled) }
                }
            )

            HorizontalDivider()

            // Seek interval
            SettingsItem(
                icon = Icons.Default.Timer,
                title = "Set Rewind and Forward Interval",
                subtitle = "$seekInterval seconds",
                onClick = {
                    seekInput = seekInterval.toString()
                    showSeekDialog = true
                }
            )

            HorizontalDivider()

            // Enable Search
            SettingsSwitchItem(
                icon = Icons.Default.Search,
                title = "Enable Search",
                subtitle = if (enableSearch) "Search bar visible on main screen" else "Search bar hidden",
                checked = enableSearch,
                onCheckedChange = { enabled ->
                    scope.launch { prefs.setEnableSearch(enabled) }
                }
            )

            HorizontalDivider()

            // Sort By
            SettingsItem(
                icon = Icons.Default.Sort,
                title = "Sort By",
                subtitle = when (sortOption) {
                    SortOption.A_TO_Z -> "A to Z"
                    SortOption.Z_TO_A -> "Z to A"
                    SortOption.LARGEST_FIRST -> "Largest First"
                    SortOption.SMALLEST_FIRST -> "Smallest First"
                    SortOption.OLDEST_FIRST -> "Oldest First"
                    SortOption.NEWEST_FIRST -> "Newest First"
                },
                onClick = { showSortMenu = true }
            )

            HorizontalDivider()

            // Media Category
            var showCategoryMenu by remember { mutableStateOf(false) }
            SettingsItem(
                icon = Icons.Default.FilterList,
                title = "Media Category",
                subtitle = when (mediaCategory) {
                    MediaCategory.AUDIO -> "Audio only"
                    MediaCategory.VIDEO -> "Video only"
                    MediaCategory.BOTH -> "Audio and Video"
                },
                onClick = { showCategoryMenu = true }
            )
            DropdownMenu(expanded = showCategoryMenu, onDismissRequest = { showCategoryMenu = false }) {
                MediaCategory.entries.forEach { cat ->
                    DropdownMenuItem(
                        text = {
                            Text(
                                when (cat) {
                                    MediaCategory.AUDIO -> "Audio only"
                                    MediaCategory.VIDEO -> "Video only"
                                    MediaCategory.BOTH -> "Audio and Video"
                                }
                            )
                        },
                        onClick = {
                            scope.launch { prefs.setMediaCategory(cat) }
                            showCategoryMenu = false
                        }
                    )
                }
            }

            HorizontalDivider()

            // Logs
            SettingsItem(
                icon = Icons.Default.BugReport,
                title = "Logs",
                subtitle = "View, share and manage diagnostic logs",
                onClick = onOpenLogs
            )

            HorizontalDivider()

            // About
            SettingsItem(
                icon = Icons.Default.Info,
                title = "About",
                subtitle = "My Audio Video Player by Mir Nasir",
                onClick = onOpenAbout
            )
        }
    }

    if (showSeekDialog) {
        AlertDialog(
            onDismissRequest = { showSeekDialog = false },
            title = { Text("Rewind / Forward Interval") },
            text = {
                OutlinedTextField(
                    value = seekInput,
                    onValueChange = { seekInput = it.filter { c -> c.isDigit() }.take(3) },
                    label = { Text("Seconds (1–300)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .semantics { contentDescription = "Enter seek interval in seconds" }
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    val sec = seekInput.toIntOrNull()
                    if (sec != null && sec in 1..300) {
                        scope.launch { prefs.setSeekIntervalSec(sec) }
                        showSeekDialog = false
                    }
                }) { Text("Apply") }
            },
            dismissButton = {
                TextButton(onClick = { showSeekDialog = false }) { Text("Cancel") }
            }
        )
    }

    DropdownMenu(expanded = showSortMenu, onDismissRequest = { showSortMenu = false }) {
        listOf(
            SortOption.A_TO_Z to "A to Z",
            SortOption.Z_TO_A to "Z to A",
            SortOption.LARGEST_FIRST to "Largest First",
            SortOption.SMALLEST_FIRST to "Smallest First",
            SortOption.OLDEST_FIRST to "Oldest First",
            SortOption.NEWEST_FIRST to "Newest First"
        ).forEach { (opt, label) ->
            DropdownMenuItem(
                text = { Text(label) },
                onClick = {
                    scope.launch { prefs.setSortOption(opt) }
                    showSortMenu = false
                }
            )
        }
    }
}

@Composable
private fun SettingsItem(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    ListItem(
        headlineContent = { Text(title) },
        supportingContent = { Text(subtitle) },
        leadingContent = { Icon(icon, contentDescription = null) },
        modifier = Modifier
            .clickable(onClick = onClick)
            .semantics { contentDescription = "$title. $subtitle" }
    )
}

@Composable
private fun SettingsSwitchItem(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    ListItem(
        headlineContent = { Text(title) },
        supportingContent = { Text(subtitle) },
        leadingContent = { Icon(icon, contentDescription = null) },
        trailingContent = {
            Switch(
                checked = checked,
                onCheckedChange = onCheckedChange,
                modifier = Modifier.semantics {
                    contentDescription = if (checked) "$title on" else "$title off"
                }
            )
        },
        modifier = Modifier.semantics { contentDescription = "$title. $subtitle" }
    )
}
