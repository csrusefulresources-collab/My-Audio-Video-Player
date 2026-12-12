package com.mirnasir.myaudiovideoplayer.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.mirnasir.myaudiovideoplayer.BuildConfig

private val guide = listOf(
    "Choosing a folder" to "Open Settings, then Browse Folders and Files. Choose Audio or Video. Only folders are listed. Double tap a folder name to go inside it. Tick the check box next to a folder to use it, and its files appear on the main screen. Show Root goes back to the storage list and Parent Folder goes up one level. Allow All Files Access once in Settings so you never pick files one by one.",
    "Playing media" to "Double tap a file in the list to play it. Play and Pause starts or stops playback. Previous and Next move through the files. Rewind and Forward jump by the interval you set in Settings. The seek bar shows the current time and the total length. Video files open on the video screen, which has full screen and landscape buttons.",
    "Search" to "Type in the search field at the top of the main screen. It looks only inside the selected folder and ignores capital letters. You can turn search off in Settings. The Clear Search button empties the field.",
    "Sorting" to "In Settings choose Sort By: A to Z, Z to A, Largest First, Smallest First, Oldest First or Newest First. Your choice is saved.",
    "Background playback" to "Turn on Background Playback in Settings to keep audio playing when the screen is locked or the app is minimized. Notification, Bluetooth and headphone buttons control playback. Video always pauses when the app is not on screen.",
    "Repeat modes" to "Long press Previous to cycle Repeat Current, Repeat Off and Repeat All. Or open Settings, then Playback Options, and pick a mode.",
    "Loops" to "Long press Rewind: the first time it sets the loop start, the second time it sets the loop end and starts the loop, the third time it clears the loop. In Playback Options you can also type the start and end in seconds. Loop is separate from Repeat Mode.",
    "Playback speed" to "Long press Forward to cycle 0.5x, 0.75x, 1.0x, 1.25x, 1.5x, 1.75x, 2.0x, 2.5x and 3.0x. Or choose a speed in Playback Options.",
    "Audio effects" to "Long press Next, or use Settings, then Audio Effects. You can switch effects on and off, adjust sliders, pick an equalizer preset, reset, restore defaults and save your own presets. Effects that your device cannot do are marked as not supported.",
    "Deleting files" to "Long press Play and Pause, or use Settings, then Media Management. You can delete the current file, select all files, select multiple files and delete the selected files. Android may ask for permission, and the app always asks you to confirm first.",
    "Open With" to "In another app such as WhatsApp, Telegram or a file manager, choose My Audio Video Player when opening or sharing an audio or video file. It plays right away.",
    "Logs" to "Settings, then Logs. View Logs shows recent events. Start Logging or Stop Logging turns recording on or off. Share Log sends the log through Android sharing. Clear Log deletes it after confirmation. Logs stay on your phone unless you share them."
)

@Composable
fun AboutScreen(onBack: () -> Unit) {
    ScreenScaffold("About", onBack) { pad ->
        Column(Modifier.padding(pad).verticalScroll(rememberScrollState()).padding(16.dp)) {
            Text("My Audio Video Player", style = MaterialTheme.typography.headlineMedium)
            Text("Created by: Mir Nasir", style = MaterialTheme.typography.titleMedium)
            Text("Version ${BuildConfig.VERSION_NAME} (build ${BuildConfig.VERSION_CODE})")
            Text("Developer: Mir Nasir", modifier = Modifier.padding(bottom = 8.dp))
            Text(
                "My Audio Video Player is a simple and powerful player for audio and video files stored on your phone. It works offline and does not use the internet.",
                modifier = Modifier.fillMaxWidth()
            )
            SectionTitle("Accessibility")
            Text("Built for blind and visually impaired users. All buttons have clear English names, work with TalkBack and other screen readers, and important changes are announced. Every long press action also has a normal menu in Settings.")
            SectionTitle("Features")
            Text("Folder browser, audio and video playback, six sort orders, search, background playback, notification and Bluetooth controls, repeat modes, A-B loop, playback speed up to 3x, audio effects with equalizer presets, file deletion, Open With support, and diagnostic logs.")
            SectionTitle("Usage Guide")
            guide.forEach { (title, body) ->
                Text(title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 12.dp))
                Text(body)
            }
        }
    }
}
