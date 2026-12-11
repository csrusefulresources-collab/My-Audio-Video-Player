package com.mirnasir.myaudiovideoplayer.ui.player

import android.app.Application
import android.content.ComponentName
import android.content.Context
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.MediaItem as ExoMediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.google.common.util.concurrent.ListenableFuture
import com.google.common.util.concurrent.MoreExecutors
import com.mirnasir.myaudiovideoplayer.MyApplication
import com.mirnasir.myaudiovideoplayer.data.*
import com.mirnasir.myaudiovideoplayer.services.PlaybackService
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

@UnstableApi
class PlayerViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as MyApplication
    private val prefs = app.preferencesRepository
    private val logger = app.appLogger
    private val mediaRepo = MediaRepository(application)

    private val _mediaList = MutableStateFlow<List<MediaItem>>(emptyList())
    val mediaList: StateFlow<List<MediaItem>> = _mediaList.asStateFlow()

    private val _filteredList = MutableStateFlow<List<MediaItem>>(emptyList())
    val filteredList: StateFlow<List<MediaItem>> = _filteredList.asStateFlow()

    private val _currentIndex = MutableStateFlow(-1)
    val currentIndex: StateFlow<Int> = _currentIndex.asStateFlow()

    private val _isPlaying = MutableStateFlow(false)
    val isPlaying: StateFlow<Boolean> = _isPlaying.asStateFlow()

    private val _positionMs = MutableStateFlow(0L)
    val positionMs: StateFlow<Long> = _positionMs.asStateFlow()

    private val _durationMs = MutableStateFlow(0L)
    val durationMs: StateFlow<Long> = _durationMs.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    private val _errorMessage = MutableStateFlow<String?>(null)
    val errorMessage: StateFlow<String?> = _errorMessage.asStateFlow()

    val backgroundPlayback = prefs.backgroundPlayback.stateIn(viewModelScope, SharingStarted.Eagerly, false)
    val seekIntervalSec = prefs.seekIntervalSec.stateIn(viewModelScope, SharingStarted.Eagerly, 10)
    val enableSearch = prefs.enableSearch.stateIn(viewModelScope, SharingStarted.Eagerly, true)
    val sortOption = prefs.sortOption.stateIn(viewModelScope, SharingStarted.Eagerly, SortOption.A_TO_Z)
    val mediaCategory = prefs.mediaCategory.stateIn(viewModelScope, SharingStarted.Eagerly, MediaCategory.BOTH)
    val playbackSpeed = prefs.playbackSpeed.stateIn(viewModelScope, SharingStarted.Eagerly, 1.0f)
    val repeatMode = prefs.repeatMode.stateIn(viewModelScope, SharingStarted.Eagerly, RepeatMode.OFF)
    val loopEnabled = prefs.loopEnabled.stateIn(viewModelScope, SharingStarted.Eagerly, false)

    private var controllerFuture: ListenableFuture<MediaController>? = null
    private var mediaController: MediaController? = null
    private var positionJob: Job? = null

    private val playerListener = object : Player.Listener {
        override fun onIsPlayingChanged(isPlaying: Boolean) {
            _isPlaying.value = isPlaying
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            if (playbackState == Player.STATE_READY) {
                _durationMs.value = mediaController?.duration ?: 0L
            }
            if (playbackState == Player.STATE_ENDED) {
                onTrackEnded()
            }
        }

        override fun onPlayerError(error: PlaybackException) {
            logger.log("Player", "Playback error: ${error.message}", error)
            _errorMessage.value = "Playback error: ${error.message ?: "Unknown"}"
        }

        override fun onMediaItemTransition(mediaItem: ExoMediaItem?, reason: Int) {
            val index = mediaController?.currentMediaItemIndex ?: -1
            _currentIndex.value = index
            _durationMs.value = mediaController?.duration ?: 0L
        }
    }

    init {
        connectToService()
        viewModelScope.launch {
            combine(prefs.selectedFolderUri, mediaCategory, sortOption) { uriStr, cat, sort ->
                Triple(uriStr, cat, sort)
            }.collect { (uriStr, cat, sort) ->
                loadMedia(uriStr?.let { Uri.parse(it) }, cat, sort)
            }
        }
        viewModelScope.launch {
            searchQuery.collect { q ->
                applyFilter(q)
            }
        }
        viewModelScope.launch {
            playbackSpeed.collect { speed ->
                mediaController?.setPlaybackSpeed(speed)
            }
        }
    }

    private fun connectToService() {
        val sessionToken = SessionToken(
            getApplication(),
            ComponentName(getApplication(), PlaybackService::class.java)
        )
        controllerFuture = MediaController.Builder(getApplication(), sessionToken).buildAsync()
        controllerFuture?.addListener({
            try {
                mediaController = controllerFuture?.get()
                mediaController?.addListener(playerListener)
                startPositionUpdates()
                logger.log("Player", "MediaController connected")
            } catch (e: Exception) {
                logger.log("Player", "Failed to connect MediaController", e)
            }
        }, MoreExecutors.directExecutor())
    }

    private fun startPositionUpdates() {
        positionJob?.cancel()
        positionJob = viewModelScope.launch {
            while (true) {
                mediaController?.let { c ->
                    if (c.isPlaying) {
                        _positionMs.value = c.currentPosition
                        // A-B loop check
                        if (loopEnabled.value) {
                            val end = prefs.loopEndMs.first()
                            if (end > 0 && c.currentPosition >= end) {
                                val start = prefs.loopStartMs.first()
                                c.seekTo(start)
                            }
                        }
                    }
                }
                delay(500)
            }
        }
    }

    private suspend fun loadMedia(folderUri: Uri?, category: MediaCategory, sort: SortOption) {
        _isLoading.value = true
        try {
            val list = mediaRepo.scanFolder(folderUri, category, sort)
            _mediaList.value = list
            applyFilter(_searchQuery.value)
            logger.log("Media", "Loaded ${list.size} items")
        } catch (e: Exception) {
            logger.log("Media", "Load failed", e)
            _errorMessage.value = "Failed to load media"
        } finally {
            _isLoading.value = false
        }
    }

    private fun applyFilter(query: String) {
        val base = _mediaList.value
        _filteredList.value = if (query.isBlank()) {
            base
        } else {
            base.filter { it.displayName.contains(query, ignoreCase = true) }
        }
    }

    fun setSearchQuery(q: String) {
        _searchQuery.value = q
    }

    fun playItem(index: Int) {
        val list = _filteredList.value
        if (index !in list.indices) return
        val controller = mediaController ?: return
        val exoItems = list.map { item ->
            ExoMediaItem.Builder()
                .setUri(item.uri)
                .setMediaId(item.id)
                .setMediaMetadata(
                    androidx.media3.common.MediaMetadata.Builder()
                        .setTitle(item.displayName)
                        .setArtist(item.artist)
                        .setAlbumTitle(item.album)
                        .build()
                )
                .build()
        }
        controller.setMediaItems(exoItems, index, 0L)
        controller.prepare()
        controller.play()
        _currentIndex.value = index
        logger.log("Player", "Playing: ${list[index].displayName}")
    }

    fun playExternalUri(uri: Uri, mimeType: String?) {
        viewModelScope.launch {
            try {
                val name = uri.lastPathSegment ?: "External media"
                val isVideo = mimeType?.startsWith("video/") == true ||
                        name.substringAfterLast('.').lowercase() in setOf("mp4", "mkv", "webm", "3gp", "avi")
                val item = MediaItem(
                    id = uri.toString(),
                    uri = uri,
                    displayName = name,
                    mimeType = mimeType ?: if (isVideo) "video/*" else "audio/*",
                    sizeBytes = 0L,
                    isVideo = isVideo
                )
                val controller = mediaController ?: return@launch
                val exoItem = ExoMediaItem.Builder().setUri(uri).setMediaId(item.id).build()
                controller.setMediaItem(exoItem)
                controller.prepare()
                controller.play()
                _mediaList.value = listOf(item)
                _filteredList.value = listOf(item)
                _currentIndex.value = 0
                logger.log("Player", "Opened external: $name")
            } catch (e: Exception) {
                logger.log("Player", "External open failed", e)
                _errorMessage.value = "Cannot open this file"
            }
        }
    }

    fun togglePlayPause() {
        mediaController?.let {
            if (it.isPlaying) it.pause() else it.play()
        }
    }

    fun playPrevious() {
        mediaController?.seekToPreviousMediaItem()
    }

    fun playNext() {
        mediaController?.seekToNextMediaItem()
    }

    fun seekBy(seconds: Int) {
        mediaController?.let {
            val newPos = (it.currentPosition + seconds * 1000L).coerceIn(0, it.duration.coerceAtLeast(0))
            it.seekTo(newPos)
        }
    }

    fun seekTo(positionMs: Long) {
        mediaController?.seekTo(positionMs)
    }

    fun cycleRepeatMode() {
        viewModelScope.launch {
            val next = when (repeatMode.value) {
                RepeatMode.OFF -> RepeatMode.ONE
                RepeatMode.ONE -> RepeatMode.ALL
                RepeatMode.ALL -> RepeatMode.OFF
            }
            prefs.setRepeatMode(next)
            mediaController?.repeatMode = when (next) {
                RepeatMode.OFF -> Player.REPEAT_MODE_OFF
                RepeatMode.ONE -> Player.REPEAT_MODE_ONE
                RepeatMode.ALL -> Player.REPEAT_MODE_ALL
            }
            logger.log("Player", "Repeat mode: $next")
        }
    }

    fun toggleLoop() {
        viewModelScope.launch {
            val enabled = !loopEnabled.value
            prefs.setLoopEnabled(enabled)
            if (enabled) {
                val pos = mediaController?.currentPosition ?: 0L
                val dur = mediaController?.duration ?: 0L
                prefs.setLoopPoints(pos, if (dur > 0) dur else pos + 30000)
            }
            logger.log("Player", "Loop: $enabled")
        }
    }

    fun setLoopPoints(start: Long, end: Long) {
        viewModelScope.launch {
            prefs.setLoopPoints(start, end)
            prefs.setLoopEnabled(true)
        }
    }

    fun cycleSpeed() {
        viewModelScope.launch {
            val speeds = listOf(0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 1.75f, 2.0f, 2.5f, 3.0f)
            val current = playbackSpeed.value
            val idx = speeds.indexOfFirst { it >= current }.let { if (it < 0) 0 else it }
            val next = speeds[(idx + 1) % speeds.size]
            prefs.setPlaybackSpeed(next)
            mediaController?.setPlaybackSpeed(next)
            logger.log("Player", "Speed: ${next}x")
        }
    }

    fun setSpeed(speed: Float) {
        viewModelScope.launch {
            prefs.setPlaybackSpeed(speed)
            mediaController?.setPlaybackSpeed(speed)
        }
    }

    private fun onTrackEnded() {
        when (repeatMode.value) {
            RepeatMode.ONE -> mediaController?.seekTo(0)
            RepeatMode.ALL, RepeatMode.OFF -> {
                // Media3 handles queue automatically for ALL; for OFF stop
                if (repeatMode.value == RepeatMode.OFF) {
                    mediaController?.pause()
                }
            }
        }
    }

    fun deleteCurrent(onResult: (Boolean) -> Unit) {
        // Deletion via SAF is limited; for MediaStore we can try
        viewModelScope.launch {
            val idx = _currentIndex.value
            val list = _filteredList.value
            if (idx !in list.indices) {
                onResult(false)
                return@launch
            }
            val item = list[idx]
            try {
                val deleted = getApplication<Application>().contentResolver.delete(item.uri, null, null) > 0
                if (deleted) {
                    val newList = _mediaList.value.filter { it.id != item.id }
                    _mediaList.value = newList
                    applyFilter(_searchQuery.value)
                    logger.log("Media", "Deleted: ${item.displayName}")
                }
                onResult(deleted)
            } catch (e: Exception) {
                logger.log("Media", "Delete failed", e)
                onResult(false)
            }
        }
    }

    fun clearError() {
        _errorMessage.value = null
    }

    override fun onCleared() {
        positionJob?.cancel()
        mediaController?.removeListener(playerListener)
        mediaController?.release()
        controllerFuture?.let { MediaController.releaseFuture(it) }
        super.onCleared()
    }
}
