package com.mirnasir.myaudiovideoplayer.ui.settings

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.mirnasir.myaudiovideoplayer.BuildConfig

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AboutScreen(onBack: () -> Unit) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("About") },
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
                .padding(16.dp)
                .semantics { contentDescription = "About My Audio Video Player" }
        ) {
            Text(
                "My Audio Video Player",
                style = MaterialTheme.typography.headlineMedium
            )
            Text(
                "Created by: Mir Nasir",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.primary
            )
            Text(
                "Version ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})",
                style = MaterialTheme.typography.bodyMedium
            )
            Spacer(Modifier.height(16.dp))

            Text(
                "A professional, accessible local audio and video player for Android. " +
                        "Built with Jetpack Compose, Material 3 and AndroidX Media3 (ExoPlayer).",
                style = MaterialTheme.typography.bodyLarge
            )
            Spacer(Modifier.height(24.dp))

            Text("Main Features", style = MaterialTheme.typography.titleLarge)
            Spacer(Modifier.height(8.dp))
            FeatureText("• Play local audio and video files")
            FeatureText("• Browse folders with Storage Access Framework")
            FeatureText("• Background audio playback with notification controls")
            FeatureText("• Search within the selected folder")
            FeatureText("• Six sorting modes (name, size, date)")
            FeatureText("• Custom rewind / forward interval")
            FeatureText("• Playback speed from 0.5x to 3.0x")
            FeatureText("• Repeat modes (Off / One / All) and A-B loop")
            FeatureText("• Audio effects (Equalizer, Bass Boost, etc.)")
            FeatureText("• Open With / Share integration from other apps")
            FeatureText("• Full diagnostic logging with share")
            FeatureText("• Designed for TalkBack and screen readers")

            Spacer(Modifier.height(24.dp))
            Text("Usage Guide", style = MaterialTheme.typography.titleLarge)
            Spacer(Modifier.height(8.dp))
            FeatureText("1. Open Settings → Browse Folders and select a folder containing media.")
            FeatureText("2. Choose Media Category (Audio / Video / Both) in Settings.")
            FeatureText("3. Tap any file on the main screen to play.")
            FeatureText("4. Use the bottom bar: Search, Previous, Rewind, Play/Pause, Forward, Next, Settings.")
            FeatureText("5. Long-press Previous for Repeat modes, Rewind for Loop, Play for delete options, Forward for speed, Next for Audio Effects.")
            FeatureText("6. Enable Background Playback in Settings to continue audio when the screen is locked.")
            FeatureText("7. Use Logs to diagnose issues; Share Log sends the file via Android share sheet.")

            Spacer(Modifier.height(24.dp))
            Text("Accessibility", style = MaterialTheme.typography.titleLarge)
            Spacer(Modifier.height(8.dp))
            FeatureText("All controls have English content descriptions. " +
                    "Focus order follows visual order. " +
                    "Important actions are available without relying only on long-press. " +
                    "Font scaling and high-contrast themes are supported.")

            Spacer(Modifier.height(24.dp))
            Text("© Mir Nasir. All rights reserved.", style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
private fun FeatureText(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodyMedium,
        modifier = Modifier.padding(vertical = 2.dp)
    )
}
