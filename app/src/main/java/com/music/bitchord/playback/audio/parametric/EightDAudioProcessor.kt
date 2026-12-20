package com.music.bitchord.playback.audio.parametric

import com.music.bitchord.playback.audio.AudioBlock
import com.music.bitchord.playback.audio.FloatAudioProcessor
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Float32 in-place 8D audio processor for [DspChain].
 * Applies sinusoidal panning, subtle interaural delay (ITD), and room ambience
 * with smooth per-sample parameter gliding so toggling never clicks.
 */
class EightDAudioProcessor : FloatAudioProcessor {

    @Volatile
    var settings: EightDAudioSettings = EightDAudioSettings()

    @Volatile
    var isShaping: Boolean = false
        private set

    private var sampleRate = 0
    private var channels = 0
    private var phase = 0.0
    private var smoothedEnabled = 0f
    private var smoothedDepth = 0f
    private var smoothedReverb = 0f

    private var delayL = FloatArray(1)
    private var delayR = FloatArray(1)
    private var delayPos = 0

    override fun configure(sampleRate: Int, channelCount: Int) {
        if (this.sampleRate != sampleRate || this.channels != channelCount) {
            this.sampleRate = sampleRate
            this.channels = channelCount
            val maxDelaySamples = ((sampleRate * 0.025f).roundToInt()).coerceAtLeast(16)
            delayL = FloatArray(maxDelaySamples)
            delayR = FloatArray(maxDelaySamples)
            delayPos = 0
            flush()
        }
    }

    override fun process(block: AudioBlock) {
        val frames = block.frameCount
        if (frames <= 0 || sampleRate <= 0 || channels != 2) {
            isShaping = false
            return
        }

        val current = settings
        val targetEnabled = if (current.enabled) 1f else 0f
        if (targetEnabled == 0f && smoothedEnabled == 0f) {
            isShaping = false
            return
        }

        isShaping = true
        val targetDepth = current.depth.coerceIn(0f, 1f)
        val targetReverb = current.reverbLevel.coerceIn(0f, 1f)
        val speed = current.rotationSpeedHz.coerceIn(0.05f, 0.5f).toDouble()
        val smoothingStep = 1f / (sampleRate * SMOOTHING_SECONDS).coerceAtLeast(1f)
        val phaseStep = TWO_PI * speed / sampleRate
        val maxItdSamples = (sampleRate * 0.00065f)
        val roomSamples = (sampleRate * 0.018f).roundToInt().coerceIn(1, delayL.size - 1)
        val samples = block.samples

        var idx = 0
        var frame = 0
        while (frame < frames) {
            val subBlock = min(TRIG_BLOCK_FRAMES, frames - frame)
            val pan = sin(phase) * smoothedDepth
            val theta = (pan + 1.0) * PI / 4.0
            val gainLeft = cos(theta).toFloat()
            val gainRight = sin(theta).toFloat()
            val itdL = if (pan > 0) (pan * maxItdSamples).toInt().coerceIn(0, delayL.size - 1) else 0
            val itdR = if (pan < 0) (-pan * maxItdSamples).toInt().coerceIn(0, delayR.size - 1) else 0

            for (b in 0 until subBlock) {
                smoothedEnabled = approach(smoothedEnabled, targetEnabled, smoothingStep)
                smoothedDepth = approach(smoothedDepth, targetDepth, smoothingStep)
                smoothedReverb = approach(smoothedReverb, targetReverb, smoothingStep)

                val inL = samples[idx]
                val inR = samples[idx + 1]

                delayL[delayPos] = inL
                delayR[delayPos] = inR

                val readL = wrapIndex(delayPos - itdL, delayL.size)
                val readR = wrapIndex(delayPos - itdR, delayR.size)
                val roomIdx = wrapIndex(delayPos - roomSamples, delayL.size)

                val delL = delayL[readL]
                val delR = delayR[readR]
                val ambL = delayR[roomIdx] * 0.22f * smoothedReverb
                val ambR = delayL[roomIdx] * 0.22f * smoothedReverb

                val wetL = delL * gainLeft + ambL
                val wetR = delR * gainRight + ambR

                samples[idx] = inL + (wetL - inL) * smoothedEnabled
                samples[idx + 1] = inR + (wetR - inR) * smoothedEnabled

                delayPos = if (delayPos + 1 == delayL.size) 0 else delayPos + 1
                idx += 2
            }
            phase = (phase + phaseStep * subBlock) % TWO_PI
            frame += subBlock
        }
    }

    override fun flush() {
        phase = 0.0
        smoothedEnabled = 0f
        smoothedDepth = settings.depth.coerceIn(0f, 1f)
        smoothedReverb = settings.reverbLevel.coerceIn(0f, 1f)
        delayL.fill(0f)
        delayR.fill(0f)
        delayPos = 0
        isShaping = false
    }

    override fun reset() {
        flush()
        sampleRate = 0
        channels = 0
    }

    private fun wrapIndex(i: Int, size: Int): Int {
        var r = i
        if (r < 0) r += size
        return r
    }

    private fun approach(current: Float, target: Float, step: Float): Float = when {
        current < target -> min(target, current + step)
        current > target -> max(target, current - step)
        else -> current
    }

    private companion object {
        const val TRIG_BLOCK_FRAMES = 16
        const val SMOOTHING_SECONDS = 0.015f
        const val TWO_PI = 2.0 * PI
    }
}
