package com.music.bitchord.playback.audio.parametric

import com.music.bitchord.playback.audio.AudioBlock
import com.music.bitchord.playback.audio.FloatAudioProcessor
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow

/**
 * Float32 in-place stereo-linked compressor + boost stage for Melodic Dark.
 * Runs before [LoudnessProcessor] so the end-of-chain limiter catches any overs.
 */
class LoudnessFxProcessor : FloatAudioProcessor {

    @Volatile
    var settings: LoudnessFxSettings = LoudnessFxSettings()

    @Volatile
    var isShaping: Boolean = false
        private set

    private var sampleRate = 0
    private var channels = 0
    private var amount = 0f
    private var envelope = 0f
    private var gain = 1f
    private var attack = 0f
    private var release = 0f

    override fun configure(sampleRate: Int, channelCount: Int) {
        if (this.sampleRate != sampleRate || this.channels != channelCount) {
            this.sampleRate = sampleRate
            this.channels = channelCount
            if (sampleRate > 0) {
                attack = 1f - exp(-1f / (0.005f * sampleRate))
                release = 1f - exp(-1f / (0.12f * sampleRate))
            }
            flush()
        }
    }

    override fun process(block: AudioBlock) {
        val frames = block.frameCount
        if (frames <= 0 || sampleRate <= 0 || channels !in 1..2) {
            isShaping = false
            return
        }

        val params = settings
        val target = if (params.enabled) 1f else 0f
        if (target == 0f && amount == 0f) {
            isShaping = false
            return
        }

        isShaping = true
        val compression = params.compression.coerceIn(0f, 1f)
        val threshold = -10f - 24f * compression
        val slope = 1f - 1f / (1f + 3f * compression)
        val makeup = -threshold * slope * 0.5f * (if (compression > 0f) 1f else 0f)
        val boost = params.boostDb.coerceIn(0f, 12f)
        val toggleStep = 1f / (sampleRate * TOGGLE_SECONDS).coerceAtLeast(1f)
        val samples = block.samples

        var f = 0
        var idx = 0
        while (f < frames) {
            val subBlock = min(BLOCK, frames - f)
            val levelDb = 20f * log10(max(envelope, 1e-6f))
            val reduction = if (compression > 0f && levelDb > threshold) (threshold - levelDb) * slope else 0f
            val targetGain = 10f.pow((boost + makeup + reduction) / 20f)
            val gainStep = (targetGain - gain) / subBlock

            for (b in 0 until subBlock) {
                val inL = samples[idx]
                val inR = if (channels == 2) samples[idx + 1] else inL
                val peakIn = max(abs(inL), abs(inR))
                envelope = if (peakIn > envelope) {
                    envelope + (peakIn - envelope) * attack
                } else {
                    envelope + (peakIn - envelope) * release
                }
                gain += gainStep
                amount = if (target > amount) min(target, amount + toggleStep) else max(target, amount - toggleStep)

                val outL = inL * gain
                samples[idx] = inL + (outL - inL) * amount
                if (channels == 2) {
                    val outR = inR * gain
                    samples[idx + 1] = inR + (outR - inR) * amount
                    idx += 2
                } else {
                    idx++
                }
            }
            f += subBlock
        }
    }

    override fun flush() {
        amount = if (settings.enabled) 1f else 0f
        envelope = 0f
        gain = 1f
        isShaping = false
    }

    override fun reset() {
        flush()
        sampleRate = 0
        channels = 0
    }

    private companion object {
        const val BLOCK = 16
        const val TOGGLE_SECONDS = 0.02f
    }
}
