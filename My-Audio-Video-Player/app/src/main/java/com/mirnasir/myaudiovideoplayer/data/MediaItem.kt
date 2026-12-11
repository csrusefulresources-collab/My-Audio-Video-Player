package com.mirnasir.myaudiovideoplayer.data

import android.net.Uri

data class MediaItem(
    val id: String,
    val uri: Uri,
    val displayName: String,
    val mimeType: String,
    val sizeBytes: Long,
    val durationMs: Long = 0L,
    val artist: String? = null,
    val album: String? = null,
    val isVideo: Boolean = false,
    val dateAdded: Long = 0L,
    val dateModified: Long = 0L
) {
    val isAudio: Boolean get() = !isVideo

    fun formattedSize(): String {
        return when {
            sizeBytes < 1024 -> "$sizeBytes B"
            sizeBytes < 1024 * 1024 -> String.format("%.1f KB", sizeBytes / 1024.0)
            sizeBytes < 1024 * 1024 * 1024 -> String.format("%.1f MB", sizeBytes / (1024.0 * 1024))
            else -> String.format("%.2f GB", sizeBytes / (1024.0 * 1024 * 1024))
        }
    }

    fun formattedDuration(): String {
        if (durationMs <= 0) return "--:--"
        val totalSeconds = durationMs / 1000
        val hours = totalSeconds / 3600
        val minutes = (totalSeconds % 3600) / 60
        val seconds = totalSeconds % 60
        return if (hours > 0) {
            String.format("%d:%02d:%02d", hours, minutes, seconds)
        } else {
            String.format("%d:%02d", minutes, seconds)
        }
    }
}

enum class SortOption {
    A_TO_Z,
    Z_TO_A,
    LARGEST_FIRST,
    SMALLEST_FIRST,
    OLDEST_FIRST,
    NEWEST_FIRST
}

enum class RepeatMode {
    OFF,
    ONE,
    ALL
}

enum class MediaCategory {
    AUDIO,
    VIDEO,
    BOTH
}
