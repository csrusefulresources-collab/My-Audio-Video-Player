package com.mirnasir.myaudiovideoplayer.data

import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileWriter
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.atomic.AtomicBoolean

class AppLogger(private val context: Context) {

    private val logFile: File by lazy {
        val dir = File(context.filesDir, "logs")
        if (!dir.exists()) dir.mkdirs()
        File(dir, "app_log.txt")
    }

    private val isLogging = AtomicBoolean(false)
    private val _logs = MutableStateFlow<List<String>>(emptyList())
    val logs: StateFlow<List<String>> = _logs.asStateFlow()

    private val dateFormat = SimpleDateFormat("yyyy-MM-dd HH:mm:ss.SSS", Locale.US)
    private val maxLogSizeBytes = 2 * 1024 * 1024 // 2 MB rotation

    fun startLogging() {
        isLogging.set(true)
        log("Logger", "Logging started")
    }

    fun stopLogging() {
        log("Logger", "Logging stopped")
        isLogging.set(false)
    }

    fun isLoggingEnabled(): Boolean = isLogging.get()

    fun log(tag: String, message: String, throwable: Throwable? = null) {
        if (!isLogging.get() && throwable == null) return
        val timestamp = dateFormat.format(Date())
        val entry = buildString {
            append("[$timestamp] [$tag] $message")
            if (throwable != null) {
                append("\n")
                append(throwable.stackTraceToString())
            }
        }
        synchronized(this) {
            try {
                rotateIfNeeded()
                FileWriter(logFile, true).use { it.appendLine(entry) }
                val current = _logs.value.toMutableList()
                current.add(entry)
                if (current.size > 500) {
                    _logs.value = current.takeLast(400)
                } else {
                    _logs.value = current
                }
            } catch (e: Exception) {
                // Silent fail for logger itself
            }
        }
    }

    private fun rotateIfNeeded() {
        if (logFile.exists() && logFile.length() > maxLogSizeBytes) {
            val backup = File(logFile.parent, "app_log_old.txt")
            if (backup.exists()) backup.delete()
            logFile.renameTo(backup)
        }
    }

    suspend fun loadLogs(): List<String> = withContext(Dispatchers.IO) {
        if (!logFile.exists()) return@withContext emptyList()
        try {
            val lines = logFile.readLines()
            _logs.value = lines.takeLast(500)
            lines
        } catch (e: Exception) {
            emptyList()
        }
    }

    suspend fun clearLogs() = withContext(Dispatchers.IO) {
        try {
            if (logFile.exists()) logFile.writeText("")
            val old = File(logFile.parent, "app_log_old.txt")
            if (old.exists()) old.delete()
            _logs.value = emptyList()
            log("Logger", "Logs cleared")
        } catch (e: Exception) {
            // ignore
        }
    }

    fun getShareIntent(): Intent? {
        return try {
            if (!logFile.exists() || logFile.length() == 0L) return null
            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                logFile
            )
            Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, "My Audio Video Player Logs")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
        } catch (e: Exception) {
            null
        }
    }
}
