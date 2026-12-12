package com.mirnasir.myaudiovideoplayer.data

import android.content.ContentUris
import android.content.Context
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.DocumentsContract
import android.provider.MediaStore
import android.provider.OpenableColumns
import com.mirnasir.myaudiovideoplayer.logging.AppLogger
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale

/** Per-kind count of media files directly inside each folder (keys are absolute folder paths). */
data class FolderIndex(val audio: Map<String, Int>, val video: Map<String, Int>) {
    fun counts(kind: MediaKind): Map<String, Int> = if (kind == MediaKind.AUDIO) audio else video
}

object MediaTypes {
    val audioExt = setOf("mp3", "aac", "m4a", "wav", "flac", "ogg", "oga", "opus", "amr", "mka")
    val videoExt = setOf("mp4", "mkv", "webm", "3gp", "avi", "m4v", "mov")

    fun kindOf(name: String?, mime: String?): MediaKind? {
        val ext = name?.substringAfterLast('.', "")?.lowercase(Locale.ROOT).orEmpty()
        return when {
            ext in audioExt -> MediaKind.AUDIO
            ext in videoExt -> MediaKind.VIDEO
            mime != null && mime.startsWith("audio/") -> MediaKind.AUDIO
            mime != null && mime.startsWith("video/") -> MediaKind.VIDEO
            mime == "application/ogg" -> MediaKind.AUDIO
            else -> null
        }
    }
}

class MediaRepository(context: Context) {
    private val ctx = context.applicationContext
    private val resolver get() = ctx.contentResolver

    // Reading DATA is the only reliable way to group MediaStore files by folder; it is read-only here.
    @Suppress("DEPRECATION")
    private val dataCol = MediaStore.MediaColumns.DATA

    suspend fun loadFolderIndex(): FolderIndex = withContext(Dispatchers.IO) {
        FolderIndex(
            audio = countFolders(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI),
            video = countFolders(MediaStore.Video.Media.EXTERNAL_CONTENT_URI)
        )
    }

    private fun countFolders(uri: Uri): Map<String, Int> {
        val map = HashMap<String, Int>()
        try {
            resolver.query(uri, arrayOf(dataCol), null, null, null)?.use { c ->
                val i = c.getColumnIndexOrThrow(dataCol)
                while (c.moveToNext()) {
                    val path = c.getString(i) ?: continue
                    val folder = path.substringBeforeLast('/', "")
                    if (folder.isNotEmpty()) map[folder] = (map[folder] ?: 0) + 1
                }
            }
        } catch (t: Throwable) {
            AppLogger.e("Browser", "Could not read the media database", t)
        }
        return map
    }

    /** Media files located directly in [folderPath] for the given kind. */
    suspend fun listPathFolder(folderPath: String, kind: MediaKind): List<MediaEntry> = withContext(Dispatchers.IO) {
        val base = if (kind == MediaKind.AUDIO) MediaStore.Audio.Media.EXTERNAL_CONTENT_URI else MediaStore.Video.Media.EXTERNAL_CONTENT_URI
        val projection = arrayOf(
            MediaStore.MediaColumns._ID,
            MediaStore.MediaColumns.DISPLAY_NAME,
            MediaStore.MediaColumns.SIZE,
            MediaStore.MediaColumns.DATE_MODIFIED,
            dataCol,
            MediaStore.Audio.AudioColumns.DURATION,
            MediaStore.Audio.AudioColumns.ARTIST,
            MediaStore.Audio.AudioColumns.ALBUM
        )
        val escaped = folderPath.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_")
        val result = ArrayList<MediaEntry>()
        try {
            resolver.query(base, projection, "$dataCol LIKE ? ESCAPE '\\'", arrayOf("$escaped/%"), null)?.use { c ->
                val iId = c.getColumnIndexOrThrow(MediaStore.MediaColumns._ID)
                val iName = c.getColumnIndexOrThrow(MediaStore.MediaColumns.DISPLAY_NAME)
                val iSize = c.getColumnIndexOrThrow(MediaStore.MediaColumns.SIZE)
                val iDate = c.getColumnIndexOrThrow(MediaStore.MediaColumns.DATE_MODIFIED)
                val iData = c.getColumnIndexOrThrow(dataCol)
                val iDur = c.getColumnIndexOrThrow(MediaStore.Audio.AudioColumns.DURATION)
                val iArtist = c.getColumnIndexOrThrow(MediaStore.Audio.AudioColumns.ARTIST)
                val iAlbum = c.getColumnIndexOrThrow(MediaStore.Audio.AudioColumns.ALBUM)
                while (c.moveToNext()) {
                    val path = c.getString(iData) ?: continue
                    if (path.substringBeforeLast('/') != folderPath) continue
                    val name = c.getString(iName) ?: File(path).name
                    result.add(
                        MediaEntry(
                            uri = ContentUris.withAppendedId(base, c.getLong(iId)),
                            name = name,
                            kind = kind,
                            durationMs = c.getLong(iDur),
                            sizeBytes = c.getLong(iSize),
                            artist = c.getString(iArtist)?.takeUnless { it.isBlank() || it == "<unknown>" },
                            album = c.getString(iAlbum)?.takeUnless { it.isBlank() || it == "<unknown>" },
                            dateModifiedMs = c.getLong(iDate) * 1000L,
                            isMediaStore = true
                        )
                    )
                }
            }
        } catch (t: Throwable) {
            AppLogger.e("MediaLoad", "Could not list media in the selected folder", t)
        }
        result
    }

    /** Media files directly inside [folderPath], read straight from storage (needs All Files Access). */
    suspend fun listFileFolder(folderPath: String, kind: MediaKind): List<MediaEntry> = withContext(Dispatchers.IO) {
        try {
            File(folderPath).listFiles()?.filter { it.isFile && MediaTypes.kindOf(it.name, null) == kind }?.map { f ->
                MediaEntry(
                    uri = Uri.fromFile(f), name = f.name, kind = kind, sizeBytes = f.length(),
                    dateModifiedMs = f.lastModified()
                )
            } ?: emptyList()
        } catch (t: Throwable) {
            AppLogger.e("MediaLoad", "Could not read the folder directly", t)
            emptyList()
        }
    }

    /** Media files directly inside a folder chosen with the system folder picker. */
    suspend fun listTreeFolder(tree: Uri, kind: MediaKind): List<MediaEntry> = withContext(Dispatchers.IO) {
        val result = ArrayList<MediaEntry>()
        try {
            val children = DocumentsContract.buildChildDocumentsUriUsingTree(tree, DocumentsContract.getTreeDocumentId(tree))
            val projection = arrayOf(
                DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                DocumentsContract.Document.COLUMN_DISPLAY_NAME,
                DocumentsContract.Document.COLUMN_MIME_TYPE,
                DocumentsContract.Document.COLUMN_SIZE,
                DocumentsContract.Document.COLUMN_LAST_MODIFIED
            )
            resolver.query(children, projection, null, null, null)?.use { c ->
                while (c.moveToNext()) {
                    val mime = c.getString(2)
                    if (mime == DocumentsContract.Document.MIME_TYPE_DIR) continue
                    val name = c.getString(1) ?: continue
                    if (MediaTypes.kindOf(name, mime) != kind) continue
                    result.add(
                        MediaEntry(
                            uri = DocumentsContract.buildDocumentUriUsingTree(tree, c.getString(0)),
                            name = name,
                            kind = kind,
                            sizeBytes = c.getLong(3),
                            dateModifiedMs = c.getLong(4),
                            isTreeDocument = true
                        )
                    )
                }
            }
        } catch (t: Throwable) {
            AppLogger.e("MediaLoad", "Could not read the folder chosen with the system picker", t)
        }
        result
    }

    suspend fun metadata(uri: Uri): MediaMeta = withContext(Dispatchers.IO) {
        val r = MediaMetadataRetriever()
        try {
            r.setDataSource(ctx, uri)
            MediaMeta(
                durationMs = r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L,
                artist = r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ARTIST),
                album = r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ALBUM)
            )
        } catch (_: Throwable) {
            MediaMeta(0L, null, null)
        } finally {
            try { r.release() } catch (_: Throwable) { }
        }
    }

    /** Builds an entry for a file received from another app. Never assumes a file path exists. */
    suspend fun entryFromExternalUri(uri: Uri): Result<MediaEntry> = withContext(Dispatchers.IO) {
        try {
            var name: String? = null
            var size = 0L
            if (uri.scheme == "content") {
                resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)?.use { c ->
                    if (c.moveToFirst()) {
                        val n = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                        val s = c.getColumnIndex(OpenableColumns.SIZE)
                        if (n >= 0) name = c.getString(n)
                        if (s >= 0 && !c.isNull(s)) size = c.getLong(s)
                    }
                }
            } else if (uri.scheme == "file") {
                val f = File(uri.path ?: "")
                name = f.name
                size = f.length()
            }
            val finalName = name ?: uri.lastPathSegment ?: "Media file"
            val mime = try { resolver.getType(uri) } catch (_: Throwable) { null }
            val kind = MediaTypes.kindOf(finalName, mime)
                ?: return@withContext Result.failure<MediaEntry>(IllegalArgumentException("This file type is not supported."))
            // Make sure the file can really be opened.
            resolver.openAssetFileDescriptor(uri, "r")?.close()
                ?: return@withContext Result.failure<MediaEntry>(IllegalStateException("The file could not be opened."))
            val meta = metadata(uri)
            Result.success(
                MediaEntry(
                    uri = uri, name = finalName, kind = kind, durationMs = meta.durationMs, sizeBytes = size,
                    artist = meta.artist, album = meta.album
                )
            )
        } catch (t: Throwable) {
            AppLogger.e("OpenWith", "Could not open the received file", t)
            Result.failure<MediaEntry>(t)
        }
    }
}
