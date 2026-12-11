package com.mirnasir.myaudiovideoplayer.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mirnasir.myaudiovideoplayer.effects.EqPresets
import com.mirnasir.myaudiovideoplayer.effects.FX
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun EffectsScreen(vm: MainViewModel, onBack: () -> Unit) {
    val state by vm.effectsState.collectAsStateWithLifecycle()
    val support by vm.effectSupport.collectAsStateWithLifecycle()
    val presets by vm.customPresets.collectAsStateWithLifecycle()
    var showPresetPicker by remember { mutableStateOf(false) }
    var showSave by remember { mutableStateOf(false) }

    ScreenScaffold("Audio Effects", onBack) { pad ->
        Column(Modifier.padding(pad).verticalScroll(rememberScrollState())) {
            Text(
                "Effects apply to audio playback. Effects marked not supported cannot run on this device.",
                modifier = Modifier.padding(16.dp)
            )
            Row(Modifier.padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = { vm.resetEffects() }, modifier = Modifier.weight(1f).heightIn(min = 48.dp)) { Text("Reset") }
                OutlinedButton(onClick = { vm.defaultEffects() }, modifier = Modifier.weight(1f).heightIn(min = 48.dp)) { Text("Default") }
            }

            SectionTitle("Equalizer")
            val eqOk = support[FX.EQ] != false
            SwitchRow(
                "Equalizer", if (eqOk) "Preset: ${state.preset}" else "Not supported on this device",
                state.isOn(FX.EQ), enabled = eqOk
            ) { vm.toggleEffect(FX.EQ, it) }
            OutlinedButton(
                onClick = { showPresetPicker = true }, enabled = eqOk,
                modifier = Modifier.padding(horizontal = 16.dp).heightIn(min = 48.dp)
            ) { Text("Equalizer Preset: ${state.preset}") }
            FX.eqBandLabels.forEachIndexed { i, label ->
                val db = state.eq[i]
                EffectSlider(
                    name = "Equalizer $label", valueText = String.format(Locale.US, "%+.0f dB", db),
                    value = db, range = -12f..12f, steps = 23, enabled = eqOk && state.isOn(FX.EQ)
                ) { vm.setEqBand(i, it.roundToInt().toFloat()) }
            }

            FX.sliders.forEach { info ->
                SectionTitle(info.title)
                val ok = support[info.key] != false
                SwitchRow(
                    info.title,
                    if (!ok) "Not supported on this device" else info.note.ifBlank { null },
                    state.isOn(info.key), enabled = ok
                ) { vm.toggleEffect(info.key, it) }
                val v = state.value(info.key)
                EffectSlider(
                    name = "${info.title} amount",
                    valueText = when (info.key) {
                        FX.REVERB -> FX.reverbNames[(v.toInt() - 1).coerceIn(0, 5)]
                        FX.BALANCE -> if (v < -0.01f) "${(-v * 100).roundToInt()} percent left" else if (v > 0.01f) "${(v * 100).roundToInt()} percent right" else "Center"
                        else -> "${(v * 100).roundToInt()} percent"
                    },
                    value = v, range = info.min..info.max, steps = info.steps,
                    enabled = ok && state.isOn(info.key)
                ) { vm.setEffectValue(info.key, if (info.key == FX.REVERB) it.roundToInt().toFloat() else it) }
            }

            SectionTitle("Custom Presets")
            Button(onClick = { showSave = true }, modifier = Modifier.padding(horizontal = 16.dp).heightIn(min = 48.dp)) {
                Text("Save Current Settings as Preset")
            }
            if (presets.isEmpty()) Text("No saved presets yet.", modifier = Modifier.padding(16.dp))
            presets.forEach { p ->
                Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(onClick = { vm.applyCustomPreset(p) }, modifier = Modifier.weight(1f).heightIn(min = 48.dp)) { Text("Apply ${p.name}") }
                    TextButton(onClick = { vm.deleteCustomPreset(p) }, modifier = Modifier.heightIn(min = 48.dp)) { Text("Delete ${p.name}") }
                }
            }
            Text("", modifier = Modifier.padding(24.dp))
        }
    }

    if (showPresetPicker) {
        AlertDialog(
            onDismissRequest = { showPresetPicker = false },
            title = { Text("Equalizer Preset") },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    EqPresets.names.forEach { n ->
                        RadioRow(n, state.preset == n) { vm.selectPreset(n); showPresetPicker = false }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showPresetPicker = false }, modifier = Modifier.heightIn(min = 48.dp)) { Text("Cancel") } }
        )
    }
    if (showSave) {
        var name by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showSave = false },
            title = { Text("Save Preset") },
            text = {
                OutlinedTextField(
                    value = name, onValueChange = { name = it.take(40) },
                    label = { Text("Preset name") }, singleLine = true, modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(
                    onClick = { vm.saveCustomPreset(name); showSave = false },
                    enabled = name.isNotBlank(), modifier = Modifier.heightIn(min = 48.dp)
                ) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { showSave = false }, modifier = Modifier.heightIn(min = 48.dp)) { Text("Cancel") } }
        )
    }
}

@Composable
private fun EffectSlider(
    name: String,
    valueText: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    steps: Int,
    enabled: Boolean,
    onChange: (Float) -> Unit
) {
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
        Text("$name: $valueText")
        Slider(
            value = value.coerceIn(range.start, range.endInclusive),
            onValueChange = onChange,
            valueRange = range,
            steps = steps,
            enabled = enabled,
            modifier = Modifier.semantics {
                contentDescription = name
                stateDescription = valueText
            }
        )
    }
}
