package com.mirnasir.myaudiovideoplayer.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.FastForward
import androidx.compose.material.icons.filled.FastRewind
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mirnasir.myaudiovideoplayer.accessibility.Fmt
import com.mirnasir.myaudiovideoplayer.player.PlayerController

/**
 * Previous, Rewind, Play/Pause, Forward, Next with their long-press actions.
 * Shared by the main screen (audio and video lists) and the video screen, so behaviour is identical.
 * Uses the position-free playback state, so it never recomposes while time ticks.
 */
@Composable
fun RowScope.TransportButtons(
    vm: MainViewModel,
    tint: Color = Color.Unspecified,
    onEffects: () -> Unit,
    onManage: () -> Unit
) {
    val playback by vm.playbackLite.collectAsStateWithLifecycle()
    val settings by vm.settings.collectAsStateWithLifecycle()
    val playing = playback.isPlaying
    val interval = settings.seekIntervalSec
    val w = Modifier.weight(1f)

    ControlButton(
        Icons.Default.SkipPrevious, "Previous", w, tint = tint,
        longClickLabel = "Change repeat mode",
        onLongClick = { vm.cycleRepeat() },
        onClick = { PlayerController.previous() }
    )
    ControlButton(
        Icons.Default.FastRewind, "Rewind $interval seconds", w, tint = tint,
        longClickLabel = "Set loop start, set loop end, or clear loop",
        onLongClick = { PlayerController.cycleLoop() },
        onClick = { PlayerController.rewind() }
    )
    ControlButton(
        if (playing) Icons.Default.Pause else Icons.Default.PlayArrow,
        if (playing) "Pause" else "Play", w, tint = tint,
        longClickLabel = "Open media management menu",
        onLongClick = onManage,
        onClick = { vm.playPause() }
    )
    ControlButton(
        Icons.Default.FastForward, "Forward $interval seconds", w, tint = tint,
        longClickLabel = "Change playback speed",
        onLongClick = { PlayerController.cycleSpeed() },
        onClick = { PlayerController.forward() }
    )
    ControlButton(
        Icons.Default.SkipNext, "Next", w, tint = tint,
        longClickLabel = "Open audio effects",
        onLongClick = onEffects,
        onClick = { PlayerController.next() }
    )
}

/** Seek slider. Only this small composable follows the playback position. */
@Composable
fun SeekBar(textColor: Color = Color.Unspecified) {
    val p by PlayerController.state.collectAsStateWithLifecycle()
    var dragging by remember { mutableStateOf(false) }
    var dragValue by remember { mutableStateOf(0f) }
    val duration = p.durationMs.coerceAtLeast(1L)
    val shown = if (dragging) dragValue else p.positionMs.toFloat().coerceIn(0f, duration.toFloat())
    // While idle the spoken value changes only every 10 seconds, so a focused slider does not keep talking.
    val spokenMs = if (dragging) shown.toLong() else (shown.toLong() / 10_000L) * 10_000L
    Column(Modifier.fillMaxWidth()) {
        Slider(
            value = shown,
            onValueChange = { dragging = true; dragValue = it },
            onValueChangeFinished = { PlayerController.seekTo(dragValue.toLong()); dragging = false },
            valueRange = 0f..duration.toFloat(),
            modifier = Modifier.semantics {
                contentDescription = "Seek bar"
                stateDescription = "${Fmt.spoken(spokenMs)} of ${Fmt.spoken(p.durationMs)}"
            }
        )
        // The slider already reports time, so these labels are hidden from screen readers.
        Row(Modifier.fillMaxWidth().clearAndSetSemantics { }, horizontalArrangement = Arrangement.SpaceBetween) {
            Text(Fmt.duration(shown.toLong()), color = textColor)
            Text(Fmt.duration(p.durationMs), color = textColor)
        }
    }
}
