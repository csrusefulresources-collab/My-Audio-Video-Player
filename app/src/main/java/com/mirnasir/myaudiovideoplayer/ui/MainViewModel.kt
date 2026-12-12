package com.mirnasir.myaudiovideoplayer.ui

import android.Manifest
import android.app.Application
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.DocumentsContract
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.util.UnstableApi
import com.mirnasir.myaudiovideoplayer.MyApp
import com.mirnasir.myaudiovideoplayer.accessibility.Announcer
import com.mirnasir.myaudiovideoplayer.data.AppSettings
import com.mirnasir.myaudiovideoplayer.data.BrowserFolder
import com.mirnasir.myaudiovideoplayer.data.FolderIndex
import com.mirnasir.myaudiovideoplayer.data.FolderSelection
import com.mirnasir.myaudiovideoplayer.data.MediaEntry
import com.mirnasir.myaudiovideoplayer.data.MediaKind
import com.mirnasir.myaudiovideoplayer.data.MediaRepository
import com.mirnasir.myaudiovideoplayer.data.SortMode
import com.mirnasir.myaudiovideoplayer.effects.CustomPreset
import com.mirnasir.myaudiovideoplayer.effects.EffectsState
import com.mirnasir.myaudiovideoplayer.effects.EqPresets
import com.mirnasir.myaudiovideoplayer.effects.FX
import com.mirnasir.myaudiovideoplayer.logging.AppLogger
import com.mirnasir.myaudiovideoplayer.player.PlayerController
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale

@OptIn(UnstableApi::class, ExperimentalCoroutinesApi::class, FlowPreview::class)
class MainViewModel(application: Application) : AndroidViewModel(application) {
    private val settingsRepo = (application as MyApp).settingsRepo
    private val repo = MediaRepository(application)

    val settings: StateFlow<AppSettings> =
        settingsRepo.settings.stateIn(viewModelScope, SharingStarted.Eagerly, AppSettings())
    val playback = PlayerController.state
    /** Same as [playback] but without the position, so screens do not recompose every 150 ms. */
    val playbackLite: StateFlow<com.mirnasir.myaudiovideoplayer.player.PlaybackUiState> =
        PlayerController.state.map { it.copy(positionMs = 0L) }.distinctUntilChanged()
            .stateIn(viewModelScope, SharingStarted.Eagerly, com.mirnasir.myaudiovideoplayer.player.PlaybackUiState())
    val effectsState = PlayerController.effectsState
    val effectSupport = PlayerController.effects.support
    val customPresets: StateFlow<List<CustomPreset>> =
        settingsRepo.customPresets.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    private val rawItems = MutableStateFlow<List<MediaEntry>>(emptyList())
    val loading = MutableStateFlow(false)
    val externalEntry = MutableStateFlow<MediaEntry?>(null)
    val query = MutableStateFlow("")
    val hasPermission = MutableStateFlow(false)
    val hasAllFiles = MutableStateFlow(false)
    val message = MutableStateFlow<String?>(null)
    val selected = MutableStateFlow<Set<String>>(emptySet())
    val selectionMode = MutableStateFlow(false)
    val pendingDelete = MutableStateFlow<List<MediaEntry>?>(null)
    val deleteRequests = MutableSharedFlow<List<MediaEntry>>(extraBufferCapacity = 1)
    val navigateTo = MutableSharedFlow<String>(extraBufferCapacity = 2)
    private val refreshTick = MutableStateFlow(0)

    val visibleItems: StateFlow<List<MediaEntry>> =
        combine(rawItems, settings, query, externalEntry) { items, s, q, ext ->
            if (ext != null) {
                listOf(ext)
            } else {
                val filtered = if (s.searchEnabled && q.isNotBlank()) {
                    val needle = q.trim().lowercase(Locale.getDefault())
                    items.filter { it.name.lowercase(Locale.getDefault()).contains(needle) }
                } else items
                sortItems(filtered, s.sortMode)
            }
        }.flowOn(Dispatchers.Default).stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    init {
        refreshPermission()
        viewModelScope.launch {
            combine(settings.map { it.folder }.distinctUntilChanged(), refreshTick, hasPermission, hasAllFiles) { f, _, p, _ -> f to p }
                .collectLatest { (f, p) -> load(f, p) }
        }
        viewModelScope.launch {
            playback.map { it.currentId to it.title }.distinctUntilChanged().drop(1).collect { (id, title) ->
                if (id != null && title.isNotBlank() && settings.value.announcePlayback) Announcer.say("Now playing $title")
            }
        }
        viewModelScope.launch {
            settings.map { it.seekIntervalSec }.distinctUntilChanged().collect { PlayerController.setSeekInterval(it) }
        }
    }

    // ---------- permissions ----------

    fun requiredPermissions(): Array<String> =
        if (Build.VERSION.SDK_INT >= 33) arrayOf(Manifest.permission.READ_MEDIA_AUDIO, Manifest.permission.READ_MEDIA_VIDEO)
        else if (Build.VERSION.SDK_INT <= 28) arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE, Manifest.permission.WRITE_EXTERNAL_STORAGE)
        else arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE)

    fun allFilesGranted(): Boolean {
        val ctx = getApplication<Application>()
        return if (Build.VERSION.SDK_INT >= 30) Environment.isExternalStorageManager()
        else ContextCompat.checkSelfPermission(ctx, Manifest.permission.READ_EXTERNAL_STORAGE) == PackageManager.PERMISSION_GRANTED
    }

    fun refreshPermission() {
        val ctx = getApplication<Application>()
        val media = requiredPermissions().all { ContextCompat.checkSelfPermission(ctx, it) == PackageManager.PERMISSION_GRANTED }
        val all = allFilesGranted()
        if (hasAllFiles.value != all) {
            hasAllFiles.value = all
            AppLogger.i("Permission", "All files access: $all")
        }
        val granted = media || all
        if (hasPermission.value != granted) {
            hasPermission.value = granted
            AppLogger.i("Permission", "Media access granted: $granted")
        }
    }

    fun onPermissionResult() {
        refreshPermission()
        refreshTick.value++
    }

    // ---------- loading the selected folder ----------

    fun reload() { refreshTick.value++ }

    private suspend fun load(folder: FolderSelection?, permitted: Boolean) {
        rawItems.value = emptyList()
        if (folder == null) return
        loading.value = true
        try {
            if (folder.isTree) {
                val list = repo.listTreeFolder(Uri.parse(folder.value), folder.kind)
                rawItems.value = list
                enrichProgressively(list)
            } else if (permitted) {
                val fromStore = repo.listPathFolder(folder.value, folder.kind)
                rawItems.value = fromStore
                if (hasAllFiles.value) {
                    // Direct file access also finds files that Android has not indexed yet.
                    val fromFiles = repo.listFileFolder(folder.value, folder.kind)
                    if (fromFiles.size > fromStore.size) {
                        rawItems.value = fromFiles
                        enrichProgressively(fromFiles)
                    }
                }
            } else {
                message.value = "Allow media access to see files in the selected folder."
            }
            AppLogger.i("MediaLoad", "Loaded ${rawItems.value.size} ${folder.kind.name.lowercase()} files")
        } catch (c: CancellationException) {
            throw c
        } catch (t: Throwable) {
            AppLogger.e("MediaLoad", "Failed to load the selected folder", t)
            message.value = "Could not read the selected folder."
        } finally {
            loading.value = false
        }
    }

    private suspend fun enrichProgressively(list: List<MediaEntry>) {
        var current = list
        for (chunk in list.chunked(25)) {
            val enriched = chunk.map { e ->
                val m = repo.metadata(e.uri)
                e.copy(durationMs = m.durationMs, artist = m.artist, album = m.album)
            }.associateBy { it.id }
            current = current.map { enriched[it.id] ?: it }
            rawItems.value = current
        }
    }

    private fun sortItems(list: List<MediaEntry>, mode: SortMode): List<MediaEntry> = when (mode) {
        SortMode.NAME_ASC -> list.sortedBy { it.name.lowercase(Locale.getDefault()) }
        SortMode.NAME_DESC -> list.sortedByDescending { it.name.lowercase(Locale.getDefault()) }
        SortMode.SIZE_DESC -> list.sortedByDescending { it.sizeBytes }
        SortMode.SIZE_ASC -> list.sortedBy { it.sizeBytes }
        SortMode.DATE_ASC -> list.sortedBy { it.dateModifiedMs }
        SortMode.DATE_DESC -> list.sortedByDescending { it.dateModifiedMs }
    }

    // ---------- playback actions ----------

    fun play(entry: MediaEntry) {
        val list = visibleItems.value
        val idx = list.indexOfFirst { it.id == entry.id }
        if (idx < 0) return
        PlayerController.playQueue(list, idx)
        if (entry.kind == MediaKind.VIDEO) navigateTo.tryEmit("video")
    }

    fun playPause() {
        if (!PlayerController.togglePlayPause()) {
            val first = visibleItems.value.firstOrNull()
            if (first == null) {
                Announcer.say("There are no media files to play")
            } else {
                play(first)
            }
            return
        }
        if (settings.value.announcePlayback) Announcer.say(if (PlayerController.player.playWhenReady) "Playing" else "Paused")
    }

    fun clearMessage() { message.value = null }

    // ---------- selection and deletion ----------

    fun startSelection() {
        selectionMode.value = true
        Announcer.say("Selection mode. Double tap files to select them.")
    }

    fun toggleSelect(id: String) {
        val s = selected.value
        selected.value = if (id in s) s - id else s + id
        Announcer.say("${selected.value.size} selected")
    }

    fun selectAll() {
        selectionMode.value = true
        selected.value = visibleItems.value.map { it.id }.toSet()
        Announcer.say("All ${selected.value.size} files selected")
    }

    fun clearSelection() {
        selected.value = emptySet()
        selectionMode.value = false
        Announcer.say("Selection cancelled")
    }

    fun requestDeleteCurrent() {
        val e = PlayerController.currentEntry
        if (e == null) Announcer.say("No file is playing") else pendingDelete.value = listOf(e)
    }

    fun requestDeleteSelected() {
        val list = visibleItems.value.filter { it.id in selected.value }
        if (list.isEmpty()) Announcer.say("No files are selected") else pendingDelete.value = list
    }

    fun confirmDelete() {
        val list = pendingDelete.value ?: return
        pendingDelete.value = null
        AppLogger.i("Delete", "User confirmed deleting ${list.size} file(s)")
        deleteRequests.tryEmit(list)
    }

    fun cancelDelete() { pendingDelete.value = null }

    fun onDeleteFinished(deleted: List<MediaEntry>, failed: Int) {
        val ids = deleted.map { it.id }.toSet()
        if (ids.isNotEmpty()) {
            rawItems.value = rawItems.value.filter { it.id !in ids }
            if (externalEntry.value?.id in ids) externalEntry.value = null
            PlayerController.removeFromQueue(ids)
        }
        selected.value = emptySet()
        selectionMode.value = false
        val text = when {
            failed == 0 && deleted.isNotEmpty() -> "Deleted ${deleted.size} ${if (deleted.size == 1) "file" else "files"}"
            deleted.isEmpty() -> "No files were deleted"
            else -> "Deleted ${deleted.size}, could not delete $failed"
        }
        message.value = text
        Announcer.say(text)
        AppLogger.i("Delete", text)
    }

    // ---------- open with / share ----------

    fun handleIntent(intent: Intent?) {
        if (intent == null) return
        val uri: Uri? = when (intent.action) {
            Intent.ACTION_VIEW -> intent.data
            Intent.ACTION_SEND ->
                if (Build.VERSION.SDK_INT >= 33) intent.getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java)
                else @Suppress("DEPRECATION") intent.getParcelableExtra(Intent.EXTRA_STREAM)
            else -> null
        }
        if (uri == null) return
        intent.action = null // handled once
        try {
            if (intent.flags and Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION != 0) {
                getApplication<Application>().contentResolver
                    .takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
        } catch (_: Throwable) { /* temporary permission is enough */ }
        viewModelScope.launch {
            repo.entryFromExternalUri(uri).onSuccess { e ->
                AppLogger.i("OpenWith", "Opened a ${e.kind.name.lowercase()} file from another app")
                externalEntry.value = e
                query.value = ""
                PlayerController.playQueue(listOf(e), 0)
                navigateTo.tryEmit(if (e.kind == MediaKind.VIDEO) "video" else "main")
            }.onFailure { t ->
                val text = if (t is IllegalArgumentException) "This file type is not supported."
                else "Could not open the file. It may be deleted, damaged, or not accessible."
                message.value = text
                Announcer.say(text)
            }
        }
    }

    fun closeExternal() {
        externalEntry.value = null
        Announcer.say("Showing the selected folder")
    }

    // ---------- settings ----------

    fun setSort(mode: SortMode) = viewModelScope.launch {
        settingsRepo.setSort(mode)
        Announcer.say("Sorted: ${mode.label}")
        AppLogger.i("Settings", "Sort mode ${mode.label}")
    }

    fun setBackground(on: Boolean) = viewModelScope.launch {
        settingsRepo.setBackground(on)
        Announcer.say(if (on) "Background playback on" else "Background playback off")
        AppLogger.i("Settings", "Background playback $on")
    }

    fun setInterval(sec: Int) = viewModelScope.launch {
        settingsRepo.setInterval(sec)
        PlayerController.setSeekInterval(sec)
        Announcer.say("Rewind and forward interval set to $sec seconds")
        AppLogger.i("Settings", "Seek interval $sec s")
    }

    fun setAnnouncePlayback(on: Boolean) = viewModelScope.launch {
        settingsRepo.setAnnounce(on)
        Announcer.say(if (on) "Playback announcements on" else "Playback announcements off")
    }

    fun setSearchEnabled(on: Boolean) = viewModelScope.launch {
        settingsRepo.setSearch(on)
        if (!on) query.value = ""
        Announcer.say(if (on) "Search enabled" else "Search disabled")
    }

    fun setLogging(on: Boolean) = viewModelScope.launch {
        AppLogger.setEnabled(on)
        settingsRepo.setLogging(on)
        Announcer.say(if (on) "Logging started" else "Logging stopped")
    }

    fun cycleRepeat() {
        PlayerController.cycleRepeat()
        viewModelScope.launch { settingsRepo.setRepeat(PlayerController.player.repeatMode) }
    }

    fun setRepeat(mode: Int) {
        PlayerController.setRepeatMode(mode)
        viewModelScope.launch { settingsRepo.setRepeat(mode) }
    }

    // ---------- folder browser ----------

    val browserPath = MutableStateFlow("")
    val browserKind = MutableStateFlow(MediaKind.AUDIO)
    val browserFolders = MutableStateFlow<List<BrowserFolder>>(emptyList())
    val browserLoading = MutableStateFlow(false)
    private var index: FolderIndex? = null

    /** Starts browsing folders of one kind from the storage roots. */
    fun startBrowse(kind: MediaKind) {
        browserKind.value = kind
        browserPath.value = ""
        index = null
        Announcer.say(if (kind == MediaKind.AUDIO) "Audio folders" else "Video folders")
        refreshBrowser()
    }

    fun setBrowserKind(kind: MediaKind) {
        browserKind.value = kind
        Announcer.say(if (kind == MediaKind.AUDIO) "Showing audio files" else "Showing video files")
        refreshBrowser()
    }

    fun browse(path: String) { browserPath.value = path; refreshBrowser() }
    fun showRoot() { browse(""); Announcer.say("Showing storage roots") }

    fun browserUp() {
        val p = browserPath.value
        if (p.isEmpty()) return
        browse(if (p == volumeRootOf(p)) "" else p.substringBeforeLast('/'))
    }

    fun refreshBrowser() {
        viewModelScope.launch {
            browserLoading.value = true
            try {
                val idx = index ?: repo.loadFolderIndex().also { index = it }
                val kind = browserKind.value
                val path = browserPath.value
                val counts = idx.counts(kind)
                val folders = withContext(Dispatchers.Default) { childFolders(counts, path) }
                browserFolders.value = folders
            } catch (c: CancellationException) {
                throw c
            } catch (t: Throwable) {
                AppLogger.e("Browser", "Could not browse folders", t)
                message.value = "Could not read this folder."
            } finally {
                browserLoading.value = false
            }
        }
    }

    private fun childFolders(counts: Map<String, Int>, path: String): List<BrowserFolder> {
        if (path.isEmpty()) {
            val roots = HashMap<String, Int>()
            counts.forEach { (folder, n) -> roots.merge(volumeRootOf(folder), n, Int::plus) }
            roots.putIfAbsent("/storage/emulated/0", 0)
            return roots.map { (root, n) -> BrowserFolder(volumeLabel(root), root, n) }.sortedBy { it.name }
        }
        val prefix = "$path/"
        val children = HashMap<String, Int>()
        counts.forEach { (folder, n) ->
            if (folder.startsWith(prefix)) children.merge(folder.removePrefix(prefix).substringBefore('/'), n, Int::plus)
        }
        return children.map { (name, n) -> BrowserFolder(name, prefix + name, n) }
            .sortedBy { it.name.lowercase(Locale.getDefault()) }
    }

    fun volumeRootOf(path: String): String {
        val seg = path.split('/').filter { it.isNotEmpty() }
        return when {
            seg.size >= 3 && seg[0] == "storage" && seg[1] == "emulated" -> "/storage/emulated/${seg[2]}"
            seg.size >= 2 && seg[0] == "storage" -> "/storage/${seg[1]}"
            seg.isNotEmpty() -> "/${seg[0]}"
            else -> "/"
        }
    }

    fun volumeLabel(root: String): String = when {
        root.startsWith("/storage/emulated") -> "Internal Storage"
        root.startsWith("/storage/") -> "External Storage (${root.substringAfterLast('/')})"
        else -> root.trimStart('/')
    }

    fun displayName(path: String): String =
        if (path.isEmpty()) "Storage Roots" else if (path == volumeRootOf(path)) volumeLabel(path) else path.substringAfterLast('/')

    fun selectBrowserFolder(): Boolean = selectFolder(browserPath.value)

    fun selectFolder(path: String): Boolean {
        if (path.isEmpty()) {
            Announcer.say("Open a folder first, then select it")
            return false
        }
        val kind = browserKind.value
        val name = displayName(path)
        viewModelScope.launch { settingsRepo.setFolder(FolderSelection(kind, false, path, name)) }
        query.value = ""
        externalEntry.value = null
        Announcer.say("Selected $name as ${if (kind == MediaKind.AUDIO) "audio" else "video"} folder")
        AppLogger.i("Browser", "Folder selected as ${kind.name.lowercase()} folder")
        return true
    }

    fun selectTreeFolder(tree: Uri) {
        val kind = browserKind.value
        viewModelScope.launch {
            val name = withContext(Dispatchers.IO) {
                try {
                    val doc = DocumentsContract.buildDocumentUriUsingTree(tree, DocumentsContract.getTreeDocumentId(tree))
                    getApplication<Application>().contentResolver.query(
                        doc, arrayOf(DocumentsContract.Document.COLUMN_DISPLAY_NAME), null, null, null
                    )?.use { c -> if (c.moveToFirst()) c.getString(0) else null }
                } catch (_: Throwable) { null }
            } ?: "Selected folder"
            settingsRepo.setFolder(FolderSelection(kind, true, tree.toString(), name))
            query.value = ""
            externalEntry.value = null
            Announcer.say("Selected $name as ${if (kind == MediaKind.AUDIO) "audio" else "video"} folder")
            AppLogger.i("Browser", "System picker folder selected")
        }
    }

    // ---------- audio effects ----------

    private fun updateEffects(s: EffectsState) = PlayerController.applyEffects(s)

    fun toggleEffect(key: String, on: Boolean) {
        updateEffects(effectsState.value.withEnabled(key, on))
        Announcer.say("${FX.title(key)} ${if (on) "on" else "off"}")
    }

    fun setEffectValue(key: String, v: Float) = updateEffects(effectsState.value.withValue(key, v))

    fun setEqBand(index: Int, db: Float) {
        val s = effectsState.value
        val eq = s.eq.toMutableList().also { it[index] = db }
        updateEffects(s.copy(eq = eq, customEq = eq, preset = "Custom"))
    }

    fun selectPreset(name: String) {
        val s = effectsState.value
        val curve = EqPresets.curve(name) ?: s.customEq
        updateEffects(s.copy(preset = name, eq = curve).withEnabled(FX.EQ, true))
        Announcer.say("Equalizer preset $name")
    }

    fun resetEffects() {
        val s = effectsState.value
        updateEffects(EffectsState(enabled = s.enabled))
        Announcer.say("Effect values reset")
    }

    fun defaultEffects() {
        updateEffects(EffectsState())
        Announcer.say("All effects turned off and set to default")
    }

    fun saveCustomPreset(name: String) {
        val clean = name.trim().take(40)
        if (clean.isEmpty()) return
        val list = customPresets.value.filter { it.name != clean } + CustomPreset(clean, effectsState.value)
        viewModelScope.launch { settingsRepo.savePresets(list) }
        Announcer.say("Preset $clean saved")
    }

    fun applyCustomPreset(p: CustomPreset) {
        updateEffects(p.state)
        Announcer.say("Preset ${p.name} applied")
    }

    fun deleteCustomPreset(p: CustomPreset) {
        viewModelScope.launch { settingsRepo.savePresets(customPresets.value.filter { it.name != p.name }) }
        Announcer.say("Preset ${p.name} deleted")
    }
}
