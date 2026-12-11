package com.mirnasir.myaudiovideoplayer.services

import android.content.Intent
import androidx.media3.common.util.UnstableApi
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import com.mirnasir.myaudiovideoplayer.logging.AppLogger
import com.mirnasir.myaudiovideoplayer.player.PlayerController

/**
 * Keeps a MediaSession alive for notification, lock-screen, Bluetooth and headset controls.
 * The ExoPlayer itself is owned by [PlayerController] and is not released here.
 */
@OptIn(UnstableApi::class)
class PlaybackService : MediaSessionService() {
    private var session: MediaSession? = null

    override fun onCreate() {
        super.onCreate()
        session = MediaSession.Builder(this, PlayerController.player).build().also { addSession(it) }
        AppLogger.i("Lifecycle", "Playback service created")
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? = session

    override fun onTaskRemoved(rootIntent: Intent?) {
        // If nothing is playing, stop the service. Background audio keeps playing otherwise.
        if (!PlayerController.player.playWhenReady || PlayerController.player.mediaItemCount == 0) {
            stopSelf()
        }
    }

    override fun onDestroy() {
        session?.release()
        session = null
        AppLogger.i("Lifecycle", "Playback service destroyed")
        super.onDestroy()
    }
}
