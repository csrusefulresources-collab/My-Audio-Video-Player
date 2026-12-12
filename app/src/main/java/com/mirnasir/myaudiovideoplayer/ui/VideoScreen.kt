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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.FullscreenExit
import androidx.compose.material.icons.filled.ScreenRotation
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.mirnasir.myaudiovideoplayer.accessibility.Announcer
import com.mirnasir.myaudiovideoplayer.player.PlayerController

/** Video screen. Has the same buttons and long-press actions as the main screen. */
@OptIn(UnstableApi::class)
@Composable
fun VideoScreen(
    vm: MainViewModel,
    onBack: () -> Unit,
    onOpenEffects: () -> Unit,
    onOpenSettings: () -> Unit
) {
    val ctx = LocalContext.current
    val activity = ctx as? Activity
    val p by vm.playbackLite.collectAsStateWithLifecycle()
    var fullScreen by remember { mutableStateOf(false) }
    var landscape by remember { mutableStateOf(false) }
    var showManage by remember { mutableStateOf(false) }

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

    // If the playing file was deleted and nothing is left, leave this screen.
    LaunchedEffect(p.hasMedia) { if (!p.hasMedia) onBack() }

    Column(Modifier.fillMaxSize().background(Color.Black)) {
        Box(Modifier.weight(1f).fillMaxWidth()) {
            AndroidView(factory = { playerView }, modifier = Modifier.fillMaxSize())
        }
        Column(Modifier.background(Color(0xFF16181C)).navigationBarsPadding().padding(8.dp)) {
            Text(p.title.ifBlank { "Video" }, color = Color.White, modifier = Modifier.padding(horizontal = 8.dp))
            SeekBar(textColor = Color.White)
            // Same order and long presses as the main screen: Back, Previous, Rewind, Play/Pause, Forward, Next, Settings.
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                ControlButton(Icons.AutoMirrored.Filled.ArrowBack, "Back to file list", Modifier.weight(1f), tint = Color.White, onClick = onBack)
                TransportButtons(vm = vm, tint = Color.White, onEffects = onOpenEffects, onManage = { showManage = true })
                ControlButton(Icons.Default.Settings, "Settings", Modifier.weight(1f), tint = Color.White, onClick = onOpenSettings)
            }
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                ControlButton(
                    if (fullScreen) Icons.Default.FullscreenExit else Icons.Default.Fullscreen,
                    if (fullScreen) "Exit full screen" else "Full screen", Modifier.weight(1f), tint = Color.White
                ) { fullScreen = !fullScreen; Announcer.say(if (fullScreen) "Full screen" else "Full screen off") }
                ControlButton(
                    Icons.Default.ScreenRotation,
                    if (landscape) "Return to automatic rotation" else "Landscape mode", Modifier.weight(1f), tint = Color.White
                ) { landscape = !landscape; Announcer.say(if (landscape) "Landscape mode" else "Automatic rotation") }
            }
        }
    }

    if (showManage) {
        ManageDialog(vm, onDismiss = { showManage = false }, onSelectionStarted = onBack)
    }
}
