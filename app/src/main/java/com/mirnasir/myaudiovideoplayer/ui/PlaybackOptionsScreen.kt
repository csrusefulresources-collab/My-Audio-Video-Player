package com.mirnasir.myaudiovideoplayer.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.Player
import com.mirnasir.myaudiovideoplayer.accessibility.Announcer
import com.mirnasir.myaudiovideoplayer.accessibility.Fmt
import com.mirnasir.myaudiovideoplayer.player.PlayerController

@Composable
fun PlaybackOptionsScreen(vm: MainViewModel, onBack: () -> Unit) {
    val p by vm.playback.collectAsStateWithLifecycle()
    var startText by remember { mutableStateOf("") }
    var endText by remember { mutableStateOf("") }

    ScreenScaffold("Playback Options", onBack) { pad ->
        Column(Modifier.padding(pad).verticalScroll(rememberScrollState())) {
            SectionTitle("Repeat Mode")
            RadioRow("Repeat Current", p.repeatMode == Player.REPEAT_MODE_ONE) { vm.setRepeat(Player.REPEAT_MODE_ONE) }
            RadioRow("Repeat Off", p.repeatMode == Player.REPEAT_MODE_OFF) { vm.setRepeat(Player.REPEAT_MODE_OFF) }
            RadioRow("Repeat All", p.repeatMode == Player.REPEAT_MODE_ALL) { vm.setRepeat(Player.REPEAT_MODE_ALL) }

            SectionTitle("A-B Loop")
            SwitchRow(
                "A-B Loop", "Repeats the section between loop start and loop end. Needs both to be set. Separate from Repeat Mode.", p.loopOn
            ) { PlayerController.toggleLoop() }
            Text(
                "Current position ${Fmt.spoken(p.positionMs)}. Loop start: ${p.loopAMs?.let { Fmt.spoken(it) } ?: "not set"}. Loop end: ${p.loopBMs?.let { Fmt.spoken(it) } ?: "not set"}.",
                modifier = Modifier.padding(horizontal = 16.dp)
            )
            Row(Modifier.padding(16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = { PlayerController.setLoopStartHere() }, modifier = Modifier.weight(1f).heightIn(min = 48.dp)) { Text("Set Start Here") }
                OutlinedButton(onClick = { PlayerController.setLoopEndHere() }, modifier = Modifier.weight(1f).heightIn(min = 48.dp)) { Text("Set End Here") }
            }
            OutlinedTextField(
                value = startText, onValueChange = { startText = it.filter { c -> c.isDigit() }.take(6) },
                label = { Text("Loop start in seconds") }, singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)
            )
            OutlinedTextField(
                value = endText, onValueChange = { endText = it.filter { c -> c.isDigit() }.take(6) },
                label = { Text("Loop end in seconds") }, singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)
            )
            Row(Modifier.padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = {
                    val a = startText.toLongOrNull()
                    val b = endText.toLongOrNull()
                    if (a == null || b == null || b <= a) {
                        Announcer.say("Enter a start and an end in seconds. The end must be after the start.")
                    } else if (p.durationMs > 0 && b * 1000 > p.durationMs) {
                        Announcer.say("The end is after the end of the file")
                    } else {
                        PlayerController.setLoopStart(a * 1000)
                        PlayerController.setLoopEnd(b * 1000)
                    }
                }, modifier = Modifier.weight(1f).heightIn(min = 48.dp)) { Text("Apply A-B Loop") }
                OutlinedButton(onClick = { PlayerController.clearLoop() }, modifier = Modifier.weight(1f).heightIn(min = 48.dp)) { Text("Clear Loop") }
            }

            SectionTitle("Playback Speed")
            PlayerController.speeds.forEach { s ->
                RadioRow(PlayerController.formatSpeed(s), kotlin.math.abs(p.speed - s) < 0.01f) { PlayerController.setSpeed(s) }
            }
        }
    }
}
