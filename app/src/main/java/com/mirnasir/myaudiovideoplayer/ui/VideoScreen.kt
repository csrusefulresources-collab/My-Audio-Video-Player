package com.mirnasir.myaudiovideoplayer.ui

import android.app.Activity
import android.content.pm.ActivityInfo
import android.view.View
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.FullscreenExit
import androidx.compose.material.icons.filled.FastForward
import androidx.compose.material.icons.filled.FastRewind
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.ScreenRotation
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.mirnasir.myaudiovideoplayer.accessibility.Announcer
import com.mirnasir.myaudiovideoplayer.accessibility.Fmt
import com.mirnasir.myaudiovideoplayer.player.PlayerController

@OptIn(UnstableApi::class)
@Composable
fun VideoScreen(vm: MainViewModel, onBack: () -> Unit) {
    val ctx = LocalContext.current
    val activity = ctx as? Activity
    val p by vm.playback.collectAsStateWithLifecycle()
    val settings by vm.settings.collectAsStateWithLifecycle()
    var fullScreen by remember { mutableStateOf(false) }
    var landscape by remember { mutableStateOf(false) }
    var dragging by remember { mutableStateOf(false) }
    var dragValue by remember { mutableStateOf(0f) }

    val playerView = remember {
        PlayerView(ctx).apply {
            useController = false
            resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS
        }
    }
    DisposableEffect(Unit) {
        playerView.player = PlayerController.player
        onDispose { playerView.player = null }
    }

    // Full screen and landscape are restored when this screen closes.
    DisposableEffect(fullScreen, landscape) {
        val window = activity?.window
        if (window != null) {
            val controller = WindowInsetsControllerCompat(window, window.decorView)
            if (fullScreen) {
                controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                controller.hide(WindowInsetsCompat.Type.systemBars())
            } else {
                controller.show(WindowInsetsCompat.Type.systemBars())
            }
        }
        activity?.requestedOrientation =
            if (landscape) ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE else ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        onDispose { }
    }
    DisposableEffect(Unit) {
        onDispose {
            activity?.window?.let { w ->
                WindowInsetsControllerCompat(w, w.decorView).show(WindowInsetsCompat.Type.systemBars())
            }
            activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        }
    }
    BackHandler { onBack() }

    val duration = p.durationMs.coerceAtLeast(1L)
    val shown = if (dragging) dragValue else p.positionMs.toFloat().coerceIn(0f, duration.toFloat())
    val interval = settings.seekIntervalSec

    Column(Modifier.fillMaxSize().background(Color.Black)) {
        Box(Modifier.weight(1f).fillMaxWidth()) {
            AndroidView(factory = { playerView }, modifier = Modifier.fillMaxSize())
        }
        Column(Modifier.background(Color(0xFF16181C)).navigationBarsPadding().padding(8.dp)) {
            Text(
                p.title.ifBlank { "Video" }, color = Color.White,
                modifier = Modifier.padding(horizontal = 8.dp)
            )
            Slider(
                value = shown,
                onValueChange = { dragging = true; dragValue = it },
                onValueChangeFinished = { PlayerController.seekTo(dragValue.toLong()); dragging = false },
                valueRange = 0f..duration.toFloat(),
                modifier = Modifier.semantics {
                    contentDescription = "Seek bar"
                    stateDescription = "${Fmt.spoken(shown.toLong())} of ${Fmt.spoken(p.durationMs)}"
                }
            )
            Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp)) {
                Text(Fmt.duration(shown.toLong()), color = Color.White, modifier = Modifier.weight(1f))
                Text(Fmt.duration(p.durationMs), color = Color.White)
            }
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                val w = Modifier.weight(1f)
                VideoButton(Icons.AutoMirrored.Filled.ArrowBack, "Back to file list", w) { onBack() }
                VideoButton(Icons.Default.SkipPrevious, "Previous", w) { PlayerController.previous() }
                VideoButton(Icons.Default.FastRewind, "Rewind $interval seconds", w) { PlayerController.rewind() }
                VideoButton(if (p.isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow, if (p.isPlaying) "Pause" else "Play", w) { vm.playPause() }
                VideoButton(Icons.Default.FastForward, "Forward $interval seconds", w) { PlayerController.forward() }
                VideoButton(Icons.Default.SkipNext, "Next", w) { PlayerController.next() }
            }
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                val w = Modifier.weight(1f)
                VideoButton(
                    if (fullScreen) Icons.Default.FullscreenExit else Icons.Default.Fullscreen,
                    if (fullScreen) "Exit full screen" else "Full screen", w
                ) { fullScreen = !fullScreen; Announcer.say(if (fullScreen) "Full screen" else "Full screen off") }
                VideoButton(
                    Icons.Default.ScreenRotation,
                    if (landscape) "Return to automatic rotation" else "Landscape mode", w
                ) { landscape = !landscape; Announcer.say(if (landscape) "Landscape mode" else "Automatic rotation") }
            }
        }
    }
}

@Composable
private fun VideoButton(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, modifier: Modifier, onClick: () -> Unit) {
    ControlButton(icon, label, modifier, tint = Color.White, onClick = onClick)
}
