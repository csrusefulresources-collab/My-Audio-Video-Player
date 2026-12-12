package com.mirnasir.myaudiovideoplayer.player

import android.app.Application
import android.content.Context
import android.content.Intent
import androidx.core.content.ContextCompat
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.audio.DefaultAudioSink
import com.mirnasir.myaudiovideoplayer.accessibility.Announcer
import com.mirnasir.myaudiovideoplayer.accessibility.Fmt
import com.mirnasir.myaudiovideoplayer.data.MediaEntry
import com.mirnasir.myaudiovideoplayer.effects.AudioEffectsManager
import com.mirnasir.myaudiovideoplayer.effects.EffectsProcessor
import com.mirnasir.myaudiovideoplayer.effects.EffectsState
import com.mirnasir.myaudiovideoplayer.logging.AppLogger
import com.mirnasir.myaudiovideoplayer.services.PlaybackService
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class PlaybackUiState(
    val currentId: String? = null,
    val title: String = "",
    val artist: String? = null,
    val isPlaying: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val speed: Float = 1f,
    val repeatMode: Int = Player.REPEAT_MODE_OFF,
    val hasVideo: Boolean = false,
    val loopOn: Boolean = false,
    val loopAMs: Long? = null,
    val loopBMs: Long? = null,
    val hasMedia: Boolean = false,
    val error: String? = null
)

/** Single shared ExoPlayer used by the UI and by [PlaybackService]. */
@OptIn(UnstableApi::class)
object PlayerController {
    val speeds = listOf(0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 1.75f, 2.0f, 2.5f, 3.0f)

    private lateinit var app: Application
    lateinit var player: ExoPlayer
        private set
    lateinit var effects: AudioEffectsManager
        private set
    private val processor = EffectsProcessor()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val _state = MutableStateFlow(PlaybackUiState())
    val state: StateFlow<PlaybackUiState> = _state.asStateFlow()
    private val _effects = MutableStateFlow(EffectsState())
    val effectsState: StateFlow<EffectsState> = _effects.asStateFlow()

    private var queue: List<MediaEntry> = emptyList()
    private var seekIntervalMs = 10_000L
    private var errorStreak = 0
    private var initialized = false

    fun init(application: Application) {
        if (initialized) return
        initialized = true
        app = application
        effects = AudioEffectsManager(processor)

        val renderers = object : DefaultRenderersFactory(app) {
            override fun buildAudioSink(
                context: Context,
                enableFloatOutput: Boolean,
                enableAudioTrackPlaybackParams: Boolean
            ): AudioSink = DefaultAudioSink.Builder(context)
                .setEnableFloatOutput(false)
                .setEnableAudioTrackPlaybackParams(enableAudioTrackPlaybackParams)
                .setAudioProcessors(arrayOf(processor))
                .build()
        }
        player = ExoPlayer.Builder(app, renderers)
            .setAudioAttributes(
                AudioAttributes.Builder().setUsage(C.USAGE_MEDIA).setContentType(C.AUDIO_CONTENT_TYPE_MUSIC).build(),
                true // handle audio focus automatically
            )
            .setHandleAudioBecomingNoisy(true)
            .setWakeMode(C.WAKE_MODE_LOCAL)
            .build()

        player.addListener(object : Player.Listener {
            override fun onEvents(p: Player, events: Player.Events) {
                refresh()
            }

            override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                _state.update { it.copy(loopAMs = null, loopBMs = null, error = null) }
                refresh()
                mediaItem?.let { AppLogger.i("Playback", "Now playing: ${mediaItem.mediaMetadata.title}") }
            }

            override fun onIsPlayingChanged(isPlaying: Boolean) {
                if (isPlaying) {
                    errorStreak = 0
                    ensureService()
                }
                AppLogger.i("Playback", if (isPlaying) "Playback started" else "Playback paused or stopped")
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                if (playbackState == Player.STATE_ENDED) {
                    val s = _state.value
                    val a = s.loopAMs
                    if (s.loopOn && a != null && s.loopBMs != null) {
                        player.seekTo(a)
                        player.play()
                    }
                }
            }

            override fun onAudioSessionIdChanged(audioSessionId: Int) {
                effects.attach(audioSessionId)
            }

            override fun onPlayerError(error: PlaybackException) {
                val name = queue.getOrNull(player.currentMediaItemIndex)?.name ?: "this file"
                AppLogger.e("PlaybackError", "Playback error for $name (${error.errorCodeName})", error)
                val message = when (error.errorCode) {
                    PlaybackException.ERROR_CODE_IO_FILE_NOT_FOUND -> "The file $name was not found. It may have been deleted."
                    PlaybackException.ERROR_CODE_IO_NO_PERMISSION -> "No permission to open $name."
                    PlaybackException.ERROR_CODE_DECODING_FAILED,
                    PlaybackException.ERROR_CODE_PARSING_CONTAINER_MALFORMED -> "The file $name is damaged or cannot be decoded."
                    PlaybackException.ERROR_CODE_PARSING_CONTAINER_UNSUPPORTED,
                    PlaybackException.ERROR_CODE_DECODER_INIT_FAILED -> "The format of $name is not supported on this device."
                    else -> "Cannot play $name."
                }
                _state.update { it.copy(error = message) }
                Announcer.say(message)
                errorStreak++
                if (errorStreak < queue.size && player.mediaItemCount > 1) {
                    player.seekToNextMediaItem()
                    player.prepare()
                    player.play()
                }
            }
        })

        scope.launch {
            while (true) {
                if (player.isPlaying) {
                    val s = _state.value
                    val a = s.loopAMs
                    val b = s.loopBMs
                    if (s.loopOn && a != null && b != null && b > a && player.currentPosition >= b) {
                        player.seekTo(a)
                    }
                    refresh()
                    delay(150)
                } else {
                    delay(1000)
                }
            }
        }
        AppLogger.i("Lifecycle", "Player created")
    }

    private fun refresh() {
        val idx = player.currentMediaItemIndex
        val entry = queue.getOrNull(idx)
        val hasItem = player.mediaItemCount > 0
        val duration = player.duration.let { if (it == C.TIME_UNSET) (entry?.durationMs ?: 0L) else it }
        _state.update {
            it.copy(
                currentId = if (hasItem) player.currentMediaItem?.mediaId else null,
                title = entry?.name ?: player.mediaMetadata.title?.toString().orEmpty(),
                artist = entry?.artist,
                isPlaying = player.isPlaying,
                positionMs = player.currentPosition.coerceAtLeast(0L),
                durationMs = duration.coerceAtLeast(0L),
                speed = player.playbackParameters.speed,
                repeatMode = player.repeatMode,
                hasVideo = hasItem && player.currentTracks.isTypeSelected(C.TRACK_TYPE_VIDEO),
                hasMedia = hasItem
            )
        }
    }

    private fun ensureService() {
        try {
            ContextCompat.startForegroundService(app, Intent(app, PlaybackService::class.java))
        } catch (t: Throwable) {
            AppLogger.w("Playback", "Could not start the playback service", t)
        }
    }

    val currentEntry: MediaEntry? get() = queue.getOrNull(player.currentMediaItemIndex)
    val isPlaying: Boolean get() = player.isPlaying
    val hasVideo: Boolean get() = _state.value.hasVideo

    fun setSeekInterval(seconds: Int) {
        seekIntervalMs = seconds.coerceIn(1, 600) * 1000L
    }

    fun playQueue(items: List<MediaEntry>, index: Int) {
        if (items.isEmpty() || index !in items.indices) return
        queue = items
        errorStreak = 0
        val mediaItems = items.map { e ->
            MediaItem.Builder()
                .setMediaId(e.id)
                .setUri(e.uri)
                .setMediaMetadata(
                    MediaMetadata.Builder().setTitle(e.name).setArtist(e.artist).setAlbumTitle(e.album).build()
                ).build()
        }
        player.setMediaItems(mediaItems, index, 0L)
        player.prepare()
        player.play()
        refresh()
    }

    fun togglePlayPause(): Boolean {
        if (player.mediaItemCount == 0) return false
        if (player.isPlaying) {
            player.pause()
        } else {
            if (player.playbackState == Player.STATE_ENDED) player.seekTo(0)
            if (player.playbackState == Player.STATE_IDLE) player.prepare()
            player.play()
        }
        return true
    }

    fun pause() {
        if (player.isPlaying) player.pause()
    }

    fun previous() {
        if (player.hasPreviousMediaItem()) player.seekToPreviousMediaItem()
        else {
            player.seekTo(0)
            Announcer.say("This is the first file")
        }
    }

    fun next() {
        if (player.hasNextMediaItem()) player.seekToNextMediaItem()
        else Announcer.say("This is the last file")
    }

    fun rewind() {
        player.seekTo((player.currentPosition - seekIntervalMs).coerceAtLeast(0L))
        refresh()
    }

    fun forward() {
        val d = player.duration
        var target = player.currentPosition + seekIntervalMs
        if (d != C.TIME_UNSET && d > 0) target = target.coerceAtMost(d)
        player.seekTo(target)
        refresh()
    }

    fun seekTo(ms: Long) {
        player.seekTo(ms.coerceAtLeast(0L))
        refresh()
    }

    fun setSpeed(speed: Float) {
        player.playbackParameters = PlaybackParameters(speed, 1f)
        Announcer.say("Playback speed ${formatSpeed(speed)}")
        AppLogger.i("Playback", "Speed set to ${formatSpeed(speed)}")
        refresh()
    }

    fun cycleSpeed() {
        val cur = player.playbackParameters.speed
        val idx = speeds.indexOfFirst { kotlin.math.abs(it - cur) < 0.01f }
        setSpeed(speeds[(idx + 1).mod(speeds.size)])
    }

    fun formatSpeed(s: Float): String = "${s}x"

    fun setRepeatMode(mode: Int) {
        player.repeatMode = mode
        Announcer.say(repeatName(mode))
        AppLogger.i("Playback", "Repeat mode: ${repeatName(mode)}")
        refresh()
    }

    /** Order required by the spec: Repeat Current, Repeat Off, Repeat All. */
    fun cycleRepeat() {
        val next = when (player.repeatMode) {
            Player.REPEAT_MODE_ONE -> Player.REPEAT_MODE_OFF
            Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ALL
            else -> Player.REPEAT_MODE_ONE
        }
        setRepeatMode(next)
    }

    fun repeatName(mode: Int) = when (mode) {
        Player.REPEAT_MODE_ONE -> "Repeat Current"
        Player.REPEAT_MODE_ALL -> "Repeat All"
        else -> "Repeat Off"
    }

    /** Loop on/off. Only works once a loop start and end exist (A-B loop). Independent of repeat mode. */
    fun toggleLoop() {
        val s = _state.value
        if (s.loopAMs != null && s.loopBMs != null) {
            val on = !s.loopOn
            _state.update { it.copy(loopOn = on) }
            Announcer.say(if (on) "Loop on" else "Loop off")
            AppLogger.i("Playback", if (on) "A-B loop on" else "A-B loop off")
        } else {
            Announcer.say("Set a loop start and end first. Long press Rewind to set them.")
        }
    }

    /** Long press on Rewind: 1st sets loop start, 2nd sets loop end and starts the loop, 3rd clears it. */
    fun cycleLoop() {
        val s = _state.value
        val pos = player.currentPosition
        when {
            s.loopAMs == null -> setLoopStart(pos)
            s.loopBMs == null -> setLoopEnd(pos)
            else -> clearLoop()
        }
    }

    fun setLoopStartHere() = setLoopStart(player.currentPosition)
    fun setLoopEndHere() = setLoopEnd(player.currentPosition)

    fun setLoopStart(ms: Long) {
        _state.update { it.copy(loopAMs = ms.coerceAtLeast(0L)) }
        Announcer.say("Loop start set to ${Fmt.spoken(ms)}. Long press Rewind again to set the loop end.")
    }

    fun setLoopEnd(ms: Long) {
        val a = _state.value.loopAMs
        if (a != null && ms <= a) {
            Announcer.say("Loop end must be after loop start")
            return
        }
        _state.update { it.copy(loopBMs = ms, loopOn = true) }
        Announcer.say("Loop end set to ${Fmt.spoken(ms)}. Loop is on.")
    }

    fun clearLoop() {
        _state.update { it.copy(loopAMs = null, loopBMs = null, loopOn = false) }
        Announcer.say("Loop cleared")
    }

    fun removeFromQueue(ids: Set<String>) {
        if (queue.isEmpty()) return
        val keepCurrent = player.currentMediaItem?.mediaId
        for (i in queue.indices.reversed()) {
            if (queue[i].id in ids) player.removeMediaItem(i)
        }
        queue = queue.filter { it.id !in ids }
        if (queue.isEmpty()) player.stop()
        if (keepCurrent != null && keepCurrent in ids) AppLogger.i("Playback", "Current file was removed from the queue")
        refresh()
    }

    fun applyEffects(newState: EffectsState) {
        _effects.value = newState
        effects.apply(newState)
    }

    fun loadSavedEffects(saved: EffectsState) {
        _effects.value = saved
        effects.apply(saved)
        effects.attach(player.audioSessionId)
    }

    fun stopAndRelease() {
        player.stop()
    }
}
