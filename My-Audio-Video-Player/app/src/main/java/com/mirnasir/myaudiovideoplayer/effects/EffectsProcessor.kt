package com.mirnasir.myaudiovideoplayer.effects

import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.BaseAudioProcessor
import androidx.media3.common.util.UnstableApi
import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * Real-time PCM processor inserted into the ExoPlayer audio pipeline.
 * Implements Echo, Stereo Enhancement, Surround Sound and Audio Balance
 * for 16-bit mono or stereo PCM. Other formats pass through untouched.
 */
@OptIn(UnstableApi::class)
class EffectsProcessor : BaseAudioProcessor() {
    @Volatile var echoOn = false
    @Volatile var echoAmount = 0f
    @Volatile var widthOn = false
    @Volatile var widthAmount = 0f
    @Volatile var surroundOn = false
    @Volatile var surroundAmount = 0f
    @Volatile var balanceOn = false
    @Volatile var balance = 0f

    private var channels = 2
    private var echoFrames = 0
    private var echoBuf = FloatArray(0)
    private var echoPos = 0
    private var surBuf = FloatArray(0)
    private var surPos = 0

    override fun onConfigure(inputAudioFormat: AudioProcessor.AudioFormat): AudioProcessor.AudioFormat {
        if (inputAudioFormat.encoding != C.ENCODING_PCM_16BIT || inputAudioFormat.channelCount !in 1..2) {
            return AudioProcessor.AudioFormat.NOT_SET
        }
        channels = inputAudioFormat.channelCount
        val rate = inputAudioFormat.sampleRate
        echoFrames = (rate * 0.32).toInt().coerceAtLeast(1)
        echoBuf = FloatArray(echoFrames * channels)
        surBuf = FloatArray((rate * 0.018).toInt().coerceAtLeast(1))
        echoPos = 0
        surPos = 0
        return inputAudioFormat
    }

    override fun onFlush() {
        echoBuf.fill(0f)
        surBuf.fill(0f)
        echoPos = 0
        surPos = 0
    }

    override fun onReset() {
        echoBuf = FloatArray(0)
        surBuf = FloatArray(0)
        echoPos = 0
        surPos = 0
    }

    override fun queueInput(inputBuffer: ByteBuffer) {
        val remaining = inputBuffer.remaining()
        if (remaining == 0) return
        val out = replaceOutputBuffer(remaining)
        out.order(ByteOrder.nativeOrder())
        inputBuffer.order(ByteOrder.nativeOrder())

        val echo = echoOn
        val width = widthOn && channels == 2
        val surround = surroundOn && channels == 2
        val bal = balanceOn && channels == 2
        if (!echo && !width && !surround && !bal) {
            out.put(inputBuffer)
            out.flip()
            return
        }

        val echoAmt = echoAmount
        val widthK = 1f + widthAmount * 1.5f
        val surK = surroundAmount * 1.5f
        val b = balance
        val gainL = if (b > 0f) 1f - b else 1f
        val gainR = if (b < 0f) 1f + b else 1f

        val frames = remaining / (2 * channels)
        for (f in 0 until frames) {
            var l = inputBuffer.short.toFloat()
            var r = if (channels == 2) inputBuffer.short.toFloat() else l

            if (width) {
                val mid = (l + r) * 0.5f
                val side = (l - r) * 0.5f * widthK
                l = mid + side
                r = mid - side
            }
            if (surround && surBuf.isNotEmpty()) {
                val side = (l - r) * 0.5f
                val delayed = surBuf[surPos]
                surBuf[surPos] = side
                surPos = (surPos + 1) % surBuf.size
                l += delayed * surK
                r -= delayed * surK
            }
            if (echo && echoBuf.isNotEmpty()) {
                val idx = echoPos * channels
                val dl = echoBuf[idx]
                echoBuf[idx] = l + dl * 0.45f
                l += dl * echoAmt
                if (channels == 2) {
                    val dr = echoBuf[idx + 1]
                    echoBuf[idx + 1] = r + dr * 0.45f
                    r += dr * echoAmt
                }
                echoPos = (echoPos + 1) % echoFrames
            }
            if (bal) {
                l *= gainL
                r *= gainR
            }
            out.putShort(clip(l))
            if (channels == 2) out.putShort(clip(r))
        }
        out.flip()
    }

    private fun clip(v: Float): Short = v.coerceIn(-32768f, 32767f).toInt().toShort()
}
