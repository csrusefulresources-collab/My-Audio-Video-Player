package com.mirnasir.myaudiovideoplayer.accessibility

import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import java.util.Locale

/** Sends short messages to screen readers (collected in MainActivity). */
object Announcer {
    private val _events = MutableSharedFlow<String>(extraBufferCapacity = 8, onBufferOverflow = BufferOverflow.DROP_OLDEST)
    val events: SharedFlow<String> = _events
    private var last = ""
    private var lastTime = 0L

    fun say(text: String) {
        val now = System.currentTimeMillis()
        if (text == last && now - lastTime < 700) return
        last = text
        lastTime = now
        _events.tryEmit(text)
    }
}

object Fmt {
    fun duration(ms: Long): String {
        if (ms <= 0) return "0:00"
        val total = ms / 1000
        val h = total / 3600
        val m = (total % 3600) / 60
        val s = total % 60
        return if (h > 0) String.format(Locale.US, "%d:%02d:%02d", h, m, s) else String.format(Locale.US, "%d:%02d", m, s)
    }

    fun spoken(ms: Long): String {
        val total = (ms.coerceAtLeast(0)) / 1000
        val h = total / 3600
        val m = (total % 3600) / 60
        val s = total % 60
        val parts = mutableListOf<String>()
        if (h > 0) parts.add("$h ${if (h == 1L) "hour" else "hours"}")
        if (m > 0) parts.add("$m ${if (m == 1L) "minute" else "minutes"}")
        if (s > 0 || parts.isEmpty()) parts.add("$s ${if (s == 1L) "second" else "seconds"}")
        return parts.joinToString(" ")
    }

    fun size(bytes: Long): String {
        if (bytes <= 0) return "Unknown size"
        val kb = bytes / 1024.0
        val mb = kb / 1024.0
        val gb = mb / 1024.0
        return when {
            gb >= 1 -> String.format(Locale.US, "%.2f GB", gb)
            mb >= 1 -> String.format(Locale.US, "%.1f MB", mb)
            else -> String.format(Locale.US, "%.0f KB", kb)
        }
    }
}
