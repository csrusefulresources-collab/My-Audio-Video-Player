package com.mirnasir.myaudiovideoplayer.effects

import org.json.JSONArray
import org.json.JSONObject

/** Description of one adjustable effect shown in the Audio Effects screen. */
data class EffectInfo(
    val key: String,
    val title: String,
    val min: Float,
    val max: Float,
    val default: Float,
    val steps: Int = 0,
    val note: String = ""
)

object FX {
    const val EQ = "eq"
    const val BASS = "bass"
    const val VIRTUALIZER = "virtualizer"
    const val ECHO = "echo"
    const val REVERB = "reverb"
    const val TREBLE = "treble"
    const val VOCAL = "vocal"
    const val STEREO = "stereo"
    const val SURROUND = "surround"
    const val BALANCE = "balance"
    const val LOUDNESS = "loudness"

    val reverbNames = listOf("Small Room", "Medium Room", "Large Room", "Medium Hall", "Large Hall", "Plate")
    val eqBandLabels = listOf("60 Hz", "230 Hz", "910 Hz", "3.6 kHz", "14 kHz")
    val eqRefHz = listOf(60.0, 230.0, 910.0, 3600.0, 14000.0)

    /** Effects with a single slider (the equalizer has its own five sliders). */
    val sliders = listOf(
        EffectInfo(BASS, "Bass Boost", 0f, 1f, 0.5f),
        EffectInfo(VIRTUALIZER, "Virtualizer", 0f, 1f, 0.5f),
        EffectInfo(ECHO, "Echo", 0f, 1f, 0.3f, note = "Works with 16-bit PCM audio."),
        EffectInfo(REVERB, "Reverb", 1f, 6f, 2f, steps = 4, note = "Room size preset."),
        EffectInfo(TREBLE, "Treble Enhancement", 0f, 1f, 0.5f, note = "Boosts high frequency bands of the equalizer."),
        EffectInfo(VOCAL, "Vocal Enhancement", 0f, 1f, 0.5f, note = "Boosts voice frequency bands of the equalizer."),
        EffectInfo(STEREO, "Stereo Enhancement", 0f, 1f, 0.5f, note = "Widens the stereo image. Needs stereo 16-bit audio."),
        EffectInfo(SURROUND, "Surround Sound", 0f, 1f, 0.5f, note = "Adds a spacious surround feel. Needs stereo 16-bit audio."),
        EffectInfo(BALANCE, "Audio Balance", -1f, 1f, 0f, note = "Left to right balance. Needs stereo 16-bit audio."),
        EffectInfo(LOUDNESS, "Loudness Enhancement", 0f, 1f, 0.3f)
    )

    fun info(key: String): EffectInfo? = sliders.firstOrNull { it.key == key }
    fun title(key: String): String = if (key == EQ) "Equalizer" else info(key)?.title ?: key
    val allKeys: List<String> = listOf(EQ) + sliders.map { it.key }
}

data class EffectsState(
    val enabled: Map<String, Boolean> = emptyMap(),
    val values: Map<String, Float> = emptyMap(),
    val preset: String = "Normal",
    val eq: List<Float> = List(5) { 0f },
    val customEq: List<Float> = List(5) { 0f }
) {
    fun isOn(key: String): Boolean = enabled[key] == true
    fun value(key: String): Float = values[key] ?: FX.info(key)?.default ?: 0f

    fun withEnabled(key: String, on: Boolean) = copy(enabled = enabled + (key to on))
    fun withValue(key: String, v: Float) = copy(values = values + (key to v))

    fun toJson(): String {
        val o = JSONObject()
        o.put("enabled", JSONObject().also { j -> enabled.forEach { (k, v) -> j.put(k, v) } })
        o.put("values", JSONObject().also { j -> values.forEach { (k, v) -> j.put(k, v.toDouble()) } })
        o.put("preset", preset)
        o.put("eq", JSONArray(eq.map { it.toDouble() }))
        o.put("customEq", JSONArray(customEq.map { it.toDouble() }))
        return o.toString()
    }

    companion object {
        fun fromJson(s: String?): EffectsState {
            if (s.isNullOrBlank()) return EffectsState()
            return try {
                val o = JSONObject(s)
                val en = mutableMapOf<String, Boolean>()
                o.optJSONObject("enabled")?.let { j -> j.keys().forEach { k -> en[k] = j.optBoolean(k) } }
                val va = mutableMapOf<String, Float>()
                o.optJSONObject("values")?.let { j -> j.keys().forEach { k -> va[k] = j.optDouble(k, 0.0).toFloat() } }
                fun arr(name: String): List<Float> {
                    val a = o.optJSONArray(name) ?: return List(5) { 0f }
                    return List(5) { i -> a.optDouble(i, 0.0).toFloat() }
                }
                EffectsState(en, va, o.optString("preset", "Normal"), arr("eq"), arr("customEq"))
            } catch (_: Exception) {
                EffectsState()
            }
        }
    }
}

data class CustomPreset(val name: String, val state: EffectsState) {
    companion object {
        fun listToJson(list: List<CustomPreset>): String {
            val a = JSONArray()
            list.forEach { a.put(JSONObject().put("name", it.name).put("state", JSONObject(it.state.toJson()))) }
            return a.toString()
        }

        fun listFromJson(s: String?): List<CustomPreset> {
            if (s.isNullOrBlank()) return emptyList()
            return try {
                val a = JSONArray(s)
                (0 until a.length()).map { i ->
                    val o = a.getJSONObject(i)
                    CustomPreset(o.getString("name"), EffectsState.fromJson(o.getJSONObject("state").toString()))
                }
            } catch (_: Exception) {
                emptyList()
            }
        }
    }
}

/** Equalizer curves in dB for the five reference bands (60 Hz, 230 Hz, 910 Hz, 3.6 kHz, 14 kHz). */
object EqPresets {
    val names = listOf("Normal", "Rock", "Pop", "Jazz", "Classical", "Dance", "Hip-Hop", "Bass Boost", "Vocal", "Custom")

    private val curves = mapOf(
        "Normal" to listOf(0f, 0f, 0f, 0f, 0f),
        "Rock" to listOf(5f, 3f, -1f, 3f, 5f),
        "Pop" to listOf(-1f, 2f, 4f, 2f, -1f),
        "Jazz" to listOf(3f, 2f, -2f, 2f, 4f),
        "Classical" to listOf(4f, 3f, -2f, 3f, 4f),
        "Dance" to listOf(6f, 4f, 0f, 2f, 4f),
        "Hip-Hop" to listOf(5f, 4f, 1f, 3f, 4f),
        "Bass Boost" to listOf(7f, 5f, 0f, 0f, 0f),
        "Vocal" to listOf(-2f, 0f, 4f, 3f, 1f)
    )

    fun curve(name: String): List<Float>? = curves[name]
}
