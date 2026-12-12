package com.mirnasir.myaudiovideoplayer.effects

import android.media.audiofx.BassBoost
import android.media.audiofx.Equalizer
import android.media.audiofx.LoudnessEnhancer
import android.media.audiofx.PresetReverb
import android.media.audiofx.Virtualizer
import androidx.media3.common.util.UnstableApi
import com.mirnasir.myaudiovideoplayer.logging.AppLogger
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlin.math.abs
import kotlin.math.ln

/** Applies [EffectsState] using Android's audio effect APIs plus [EffectsProcessor]. */
@OptIn(UnstableApi::class)
class AudioEffectsManager(private val processor: EffectsProcessor) {
    private var session = 0
    private var equalizer: Equalizer? = null
    private var bassBoost: BassBoost? = null
    private var virtualizer: Virtualizer? = null
    private var loudness: LoudnessEnhancer? = null
    private var reverb: PresetReverb? = null
    private var state = EffectsState()

    private val _support = MutableStateFlow(defaultSupport())
    /** key -> true if the effect works on this device with the current audio session. */
    val support: StateFlow<Map<String, Boolean>> = _support

    private fun defaultSupport(): Map<String, Boolean> = FX.allKeys.associateWith { true }

    @Synchronized
    fun attach(sessionId: Int) {
        if (sessionId == session) return
        releaseEffects()
        session = sessionId
        if (sessionId == 0) {
            _support.value = defaultSupport()
            return
        }
        val sup = defaultSupport().toMutableMap()
        equalizer = create("Equalizer") { Equalizer(0, sessionId) }
        bassBoost = create("BassBoost") { BassBoost(0, sessionId) }
        virtualizer = create("Virtualizer") { Virtualizer(0, sessionId) }
        loudness = create("LoudnessEnhancer") { LoudnessEnhancer(sessionId) }
        reverb = create("PresetReverb") { PresetReverb(0, sessionId) }
        sup[FX.EQ] = equalizer != null
        sup[FX.TREBLE] = equalizer != null
        sup[FX.VOCAL] = equalizer != null
        sup[FX.BASS] = bassBoost?.strengthSupported == true
        sup[FX.VIRTUALIZER] = virtualizer?.strengthSupported == true
        sup[FX.LOUDNESS] = loudness != null
        sup[FX.REVERB] = reverb != null
        _support.value = sup
        apply(state)
    }

    private fun <T> create(name: String, block: () -> T): T? = try {
        block()
    } catch (t: Throwable) {
        AppLogger.w("Effects", "$name is not available on this device", t)
        null
    }

    @Synchronized
    fun apply(newState: EffectsState) {
        state = newState
        // Processor-based effects (always real, independent of the audio session).
        processor.echoOn = state.isOn(FX.ECHO)
        processor.echoAmount = state.value(FX.ECHO) * 0.8f
        processor.widthOn = state.isOn(FX.STEREO)
        processor.widthAmount = state.value(FX.STEREO)
        processor.surroundOn = state.isOn(FX.SURROUND)
        processor.surroundAmount = state.value(FX.SURROUND)
        processor.balanceOn = state.isOn(FX.BALANCE)
        processor.balance = state.value(FX.BALANCE)

        guard("Equalizer") { applyEqualizer() }
        guard("BassBoost") {
            bassBoost?.let {
                it.enabled = state.isOn(FX.BASS)
                if (it.strengthSupported) it.setStrength((state.value(FX.BASS) * 1000).toInt().coerceIn(0, 1000).toShort())
            }
        }
        guard("Virtualizer") {
            virtualizer?.let {
                it.enabled = state.isOn(FX.VIRTUALIZER)
                if (it.strengthSupported) it.setStrength((state.value(FX.VIRTUALIZER) * 1000).toInt().coerceIn(0, 1000).toShort())
            }
        }
        guard("Loudness") {
            loudness?.let {
                it.setTargetGain((state.value(FX.LOUDNESS) * 1000).toInt())
                it.enabled = state.isOn(FX.LOUDNESS)
            }
        }
        guard("Reverb") {
            reverb?.let {
                it.preset = state.value(FX.REVERB).toInt().coerceIn(1, 6).toShort()
                it.enabled = state.isOn(FX.REVERB)
            }
        }
    }

    private fun applyEqualizer() {
        val eq = equalizer ?: return
        val range = eq.bandLevelRange
        val minLevel = range[0].toInt()
        val maxLevel = range[1].toInt()
        val eqOn = state.isOn(FX.EQ)
        val trebleOn = state.isOn(FX.TREBLE)
        val vocalOn = state.isOn(FX.VOCAL)
        for (band in 0 until eq.numberOfBands) {
            val centerHz = eq.getCenterFreq(band.toShort()) / 1000.0
            var db = 0f
            if (eqOn) db += state.eq[nearestRef(centerHz)]
            if (trebleOn) db += state.value(FX.TREBLE) * 8f * trebleWeight(centerHz)
            if (vocalOn) db += state.value(FX.VOCAL) * 6f * vocalWeight(centerHz)
            val mb = (db * 100).toInt().coerceIn(minLevel, maxLevel)
            eq.setBandLevel(band.toShort(), mb.toShort())
        }
        eq.enabled = eqOn || trebleOn || vocalOn
    }

    private fun nearestRef(hz: Double): Int {
        var best = 0
        var bestDist = Double.MAX_VALUE
        FX.eqRefHz.forEachIndexed { i, ref ->
            val d = abs(ln(hz.coerceAtLeast(1.0)) - ln(ref))
            if (d < bestDist) { bestDist = d; best = i }
        }
        return best
    }

    private fun trebleWeight(hz: Double) = when {
        hz >= 4000 -> 1f
        hz >= 2000 -> 0.5f
        else -> 0f
    }

    private fun vocalWeight(hz: Double) = when {
        hz in 1000.0..4000.0 -> 1f
        hz in 500.0..1000.0 || hz in 4000.0..6000.0 -> 0.5f
        else -> 0f
    }

    private inline fun guard(name: String, block: () -> Unit) {
        try {
            block()
        } catch (t: Throwable) {
            AppLogger.e("Effects", "Could not apply $name", t)
        }
    }

    @Synchronized
    fun releaseEffects() {
        listOf<android.media.audiofx.AudioEffect?>(equalizer, bassBoost, virtualizer, loudness, reverb).forEach {
            try { it?.release() } catch (_: Throwable) { }
        }
        equalizer = null; bassBoost = null; virtualizer = null; loudness = null; reverb = null
        session = 0
    }
}
