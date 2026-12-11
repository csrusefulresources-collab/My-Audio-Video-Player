package com.mirnasir.myaudiovideoplayer.logging

import android.content.Context
import android.util.Log
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.Executors

/**
 * Local diagnostic log. Writes only to app-private storage, rotates at [MAX_BYTES],
 * and never records media contents or personal data (file names only, no paths).
 */
object AppLogger {
    private const val MAX_BYTES = 512 * 1024L
    private const val VIEW_BYTES = 200 * 1024L

    @Volatile private var enabled = true
    private var dir: File? = null
    private val executor = Executors.newSingleThreadExecutor { r -> Thread(r, "app-logger").apply { isDaemon = true } }
    private val format = SimpleDateFormat("yyyy-MM-dd HH:mm:ss.SSS Z", Locale.US)

    fun init(context: Context) {
        dir = File(context.applicationContext.filesDir, "logs").apply { mkdirs() }
    }

    val isEnabled: Boolean get() = enabled

    fun setEnabled(value: Boolean) {
        if (value) {
            enabled = true
            write("INFO", "Logging", "Logging started", null, force = true)
        } else {
            write("INFO", "Logging", "Logging stopped", null, force = true)
            enabled = false
        }
    }

    fun i(tag: String, msg: String) = write("INFO", tag, msg, null)
    fun w(tag: String, msg: String, t: Throwable? = null) = write("WARN", tag, msg, t)
    fun e(tag: String, msg: String, t: Throwable? = null) = write("ERROR", tag, msg, t)

    private fun write(level: String, tag: String, msg: String, t: Throwable?, force: Boolean = false) {
        if (!enabled && !force) return
        val now = System.currentTimeMillis()
        val trace = t?.let { Log.getStackTraceString(it) }
        Log.println(if (level == "ERROR") Log.ERROR else Log.INFO, "MAVP-$tag", msg)
        executor.execute {
            try {
                val d = dir ?: return@execute
                val file = File(d, "app.log")
                if (file.exists() && file.length() > MAX_BYTES) {
                    val old = File(d, "app.log.1")
                    old.delete()
                    file.renameTo(old)
                }
                val line = StringBuilder()
                    .append(format.format(Date(now))).append(" [").append(level).append("] ")
                    .append(tag).append(": ").append(msg).append('\n')
                if (!trace.isNullOrBlank()) line.append(trace).append('\n')
                File(d, "app.log").appendText(line.toString())
            } catch (_: Throwable) {
                // Logging must never crash the app.
            }
        }
    }

    /** Reads the newest part of the log (older rotated file first). */
    fun readRecent(): String {
        val d = dir ?: return ""
        val parts = listOf(File(d, "app.log.1"), File(d, "app.log")).filter { it.exists() }
        val text = parts.joinToString("") { runCatching { it.readText() }.getOrDefault("") }
        return if (text.length > VIEW_BYTES) "...(older entries trimmed)...\n" + text.takeLast(VIEW_BYTES.toInt()) else text
    }

    fun clear() {
        executor.execute {
            val d = dir ?: return@execute
            File(d, "app.log").delete()
            File(d, "app.log.1").delete()
        }
    }

    /** Copies the whole log into the cache folder for sharing. Returns null if empty. */
    fun exportForShare(context: Context): File? {
        val d = dir ?: return null
        val out = File(File(context.cacheDir, "shared_logs").apply { mkdirs() }, "my-audio-video-player-log.txt")
        val text = listOf(File(d, "app.log.1"), File(d, "app.log")).filter { it.exists() }
            .joinToString("") { runCatching { it.readText() }.getOrDefault("") }
        if (text.isBlank()) return null
        out.writeText(text)
        return out
    }
}
