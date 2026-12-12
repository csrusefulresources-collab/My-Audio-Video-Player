package com.mirnasir.myaudiovideoplayer.data

import android.net.Uri

enum class MediaKind { AUDIO, VIDEO }

enum class SortMode(val label: String) {
    NAME_ASC("A to Z"),
    NAME_DESC("Z to A"),
    SIZE_DESC("Largest First"),
    SIZE_ASC("Smallest First"),
    DATE_ASC("Oldest First"),
    DATE_DESC("Newest First")
}

data class MediaEntry(
    val uri: Uri,
    val name: String,
    val kind: MediaKind,
    val durationMs: Long = 0L,
    val sizeBytes: Long = 0L,
    val artist: String? = null,
    val album: String? = null,
    val dateModifiedMs: Long = 0L,
    val isMediaStore: Boolean = false,
    val isTreeDocument: Boolean = false
) {
    val id: String get() = uri.toString()
}

/** The one folder currently selected for the main screen. */
data class FolderSelection(
    val kind: MediaKind,
    val isTree: Boolean,
    val value: String,
    val displayName: String
)

data class BrowserFolder(val name: String, val path: String, val count: Int)

data class AppSettings(
    val sortMode: SortMode = SortMode.NAME_ASC,
    val backgroundPlayback: Boolean = false,
    val seekIntervalSec: Int = 10,
    val searchEnabled: Boolean = true,
    val loggingEnabled: Boolean = true,
    val folder: FolderSelection? = null,
    val repeatMode: Int = 0,
    val announcePlayback: Boolean = false
)

data class MediaMeta(val durationMs: Long, val artist: String?, val album: String?)
