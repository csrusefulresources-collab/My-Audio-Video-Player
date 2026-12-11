package com.mirnasir.myaudiovideoplayer.data

import android.content.ContentUris
import android.content.Context
import android.database.Cursor
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.provider.DocumentsContract
import android.provider.MediaStore
import android.provider.OpenableColumns
import androidx.documentfile.provider.DocumentFile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.UUID

class MediaRepository(private val context: Context) {

    private val audioExtensions = setOf("mp3", "aac", "m4a", "wav", "flac", "ogg", "opus", "amr", "wma")
    private val videoExtensions = setOf("mp4", "mkv", "webm", "3gp", "avi", "mov", "m4v", "ts")

    suspend fun scanFolder(
        folderUri: Uri?,
        category: MediaCategory,
        sort: SortOption
    ): List<MediaItem> = withContext(Dispatchers.IO) {
        if (folderUri == null) {
            return@withContext scanMediaStore(category, sort)
        }
        try {
            val treeUri = folderUri
            val documentFile = DocumentFile.fromTreeUri(context, treeUri)
            if (documentFile == null || !documentFile.isDirectory) {
                return@withContext emptyList()
            }
            val items = mutableListOf<MediaItem>()
            scanDocumentFile(documentFile, category, items)
            sortItems(items, sort)
        } catch (e: Exception) {
            emptyList()
        }
    }

    private fun scanDocumentFile(
        dir: DocumentFile,
        category: MediaCategory,
        out: MutableList<MediaItem>
    ) {
        val files = dir.listFiles() ?: return
        for (file in files) {
            if (file.isDirectory) {
                // Optionally recurse one level; for performance limit depth
                // scanDocumentFile(file, category, out)
                continue
            }
            val name = file.name ?: continue
            val ext = name.substringAfterLast('.', "").lowercase()
            val isVideo = ext in videoExtensions
            val isAudio = ext in audioExtensions
            val include = when (category) {
                MediaCategory.AUDIO -> isAudio
                MediaCategory.VIDEO -> isVideo
                MediaCategory.BOTH -> isAudio || isVideo
            }
            if (!include) continue
            val mime = file.type ?: if (isVideo) "video/*" else "audio/*"
            val size = file.length()
            val lastMod = file.lastModified()
            out.add(
                MediaItem(
                    id = file.uri.toString(),
                    uri = file.uri,
                    displayName = name,
                    mimeType = mime,
                    sizeBytes = size,
                    durationMs = 0L, // filled lazily
                    isVideo = isVideo,
                    dateModified = lastMod,
                    dateAdded = lastMod
                )
            )
        }
    }

    private fun scanMediaStore(category: MediaCategory, sort: SortOption): List<MediaItem> {
        val items = mutableListOf<MediaItem>()
        if (category == MediaCategory.AUDIO || category == MediaCategory.BOTH) {
            items.addAll(queryMediaStore(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, false))
        }
        if (category == MediaCategory.VIDEO || category == MediaCategory.BOTH) {
            items.addAll(queryMediaStore(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, true))
        }
        return sortItems(items, sort)
    }

    private fun queryMediaStore(collection: Uri, isVideo: Boolean): List<MediaItem> {
        val list = mutableListOf<MediaItem>()
        val projection = arrayOf(
            MediaStore.MediaColumns._ID,
            MediaStore.MediaColumns.DISPLAY_NAME,
            MediaStore.MediaColumns.MIME_TYPE,
            MediaStore.MediaColumns.SIZE,
            MediaStore.MediaColumns.DATE_ADDED,
            MediaStore.MediaColumns.DATE_MODIFIED,
            if (isVideo) MediaStore.Video.Media.DURATION else MediaStore.Audio.Media.DURATION,
            if (isVideo) null else MediaStore.Audio.Media.ARTIST,
            if (isVideo) null else MediaStore.Audio.Media.ALBUM
        ).filterNotNull().toTypedArray()

        val selection = "${MediaStore.MediaColumns.SIZE} > 0"
        try {
            context.contentResolver.query(
                collection,
                projection,
                selection,
                null,
                null
            )?.use { cursor ->
                val idCol = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns._ID)
                val nameCol = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns.DISPLAY_NAME)
                val mimeCol = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns.MIME_TYPE)
                val sizeCol = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns.SIZE)
                val dateAddedCol = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns.DATE_ADDED)
                val dateModCol = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns.DATE_MODIFIED)
                val durationCol = cursor.getColumnIndex(
                    if (isVideo) MediaStore.Video.Media.DURATION else MediaStore.Audio.Media.DURATION
                )
                val artistCol = if (!isVideo) cursor.getColumnIndex(MediaStore.Audio.Media.ARTIST) else -1
                val albumCol = if (!isVideo) cursor.getColumnIndex(MediaStore.Audio.Media.ALBUM) else -1

                while (cursor.moveToNext()) {
                    val id = cursor.getLong(idCol)
                    val uri = ContentUris.withAppendedId(collection, id)
                    val name = cursor.getString(nameCol) ?: "Unknown"
                    val mime = cursor.getString(mimeCol) ?: if (isVideo) "video/*" else "audio/*"
                    val size = cursor.getLong(sizeCol)
                    val duration = if (durationCol >= 0) cursor.getLong(durationCol) else 0L
                    val dateAdded = cursor.getLong(dateAddedCol) * 1000
                    val dateMod = cursor.getLong(dateModCol) * 1000
                    val artist = if (artistCol >= 0) cursor.getString(artistCol) else null
                    val album = if (albumCol >= 0) cursor.getString(albumCol) else null
                    list.add(
                        MediaItem(
                            id = id.toString(),
                            uri = uri,
                            displayName = name,
                            mimeType = mime,
                            sizeBytes = size,
                            durationMs = duration,
                            artist = artist,
                            album = album,
                            isVideo = isVideo,
                            dateAdded = dateAdded,
                            dateModified = dateMod
                        )
                    )
                }
            }
        } catch (e: Exception) {
            // permission or other issues
        }
        return list
    }

    private fun sortItems(items: List<MediaItem>, sort: SortOption): List<MediaItem> {
        return when (sort) {
            SortOption.A_TO_Z -> items.sortedBy { it.displayName.lowercase() }
            SortOption.Z_TO_A -> items.sortedByDescending { it.displayName.lowercase() }
            SortOption.LARGEST_FIRST -> items.sortedByDescending { it.sizeBytes }
            SortOption.SMALLEST_FIRST -> items.sortedBy { it.sizeBytes }
            SortOption.OLDEST_FIRST -> items.sortedBy { it.dateModified }
            SortOption.NEWEST_FIRST -> items.sortedByDescending { it.dateModified }
        }
    }

    suspend fun getDuration(uri: Uri): Long = withContext(Dispatchers.IO) {
        try {
            val retriever = MediaMetadataRetriever()
            retriever.setDataSource(context, uri)
            val duration = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
            retriever.release()
            duration?.toLongOrNull() ?: 0L
        } catch (e: Exception) {
            0L
        }
    }

    suspend fun getMetadata(uri: Uri): Pair<String?, String?> = withContext(Dispatchers.IO) {
        try {
            val retriever = MediaMetadataRetriever()
            retriever.setDataSource(context, uri)
            val artist = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ARTIST)
            val album = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ALBUM)
            retriever.release()
            artist to album
        } catch (e: Exception) {
            null to null
        }
    }

    fun isSupported(name: String, mime: String?): Boolean {
        val ext = name.substringAfterLast('.', "").lowercase()
        if (ext in audioExtensions || ext in videoExtensions) return true
        if (mime != null && (mime.startsWith("audio/") || mime.startsWith("video/"))) return true
        return false
    }
}
