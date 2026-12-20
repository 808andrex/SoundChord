package com.music.bitchord.playback.audio.parametric

import com.music.bitchord.playback.audio.AudioBlock
import com.music.bitchord.playback.audio.FloatAudioProcessor
import kotlin.math.pow

/**
 * Float32 in-place parametric biquad equalizer for SoundChord's [DspChain].
 * Supports dynamic parametric bands (PK, LSC, HSC, LPQ, HPQ), smooth
 * 30ms crossfade when the curve changes, preamp gain, and lookahead [PeakLimiter].
 */
class ParametricBiquadProcessor : FloatAudioProcessor {

    private var sampleRate = 0
    private var channels = 0

    @Volatile
    private var design: ParametricEQ? = null

    @Volatile
    private var designVersion = 0
    private var builtVersion = -1

    private var bank: FilterBank? = null
    private var fadingFrom: FilterBank? = null
    private var fading = false
    private var fadePos = 0
    private var fadeLength = 0
    private var snapNextDesign = true

    private var work = DoubleArray(0)
    private var fadeWork = DoubleArray(0)
    private val limiter = PeakLimiter()

    val isEnabled: Boolean
        get() = design != null

    @Volatile
    var isShaping: Boolean = false
        private set

    fun applyProfile(parametricEQ: ParametricEQ) {
        design = parametricEQ
        designVersion++
    }

    fun disable() {
        design = null
        designVersion++
    }

    override fun configure(sampleRate: Int, channelCount: Int) {
        if (this.sampleRate != sampleRate || this.channels != channelCount) {
            this.sampleRate = sampleRate
            this.channels = channelCount
            this.bank = null
            this.builtVersion = -1
            this.fading = false
            this.fadingFrom = null
            this.snapNextDesign = true
            limiter.configure(sampleRate, channelCount)
        }
    }

    override fun flush() {
        bank?.reset()
        limiter.reset()
        fading = false
        fadingFrom = null
        snapNextDesign = true
    }

    override fun reset() {
        flush()
        sampleRate = 0
        channels = 0
        bank = null
        builtVersion = -1
    }

    override fun process(block: AudioBlock) {
        val frames = block.frameCount
        if (frames <= 0 || channels <= 0 || sampleRate <= 0) return

        syncDesign()
        if (bank == null && !fading && limiter.isResting) {
            isShaping = false
            return
        }

        isShaping = true
        val count = frames * channels
        ensureWork(count)
        val samples = block.samples
        for (i in 0 until count) {
            work[i] = samples[i].toDouble()
        }

        if (fading) {
            System.arraycopy(work, 0, fadeWork, 0, count)
            fadingFrom?.process(fadeWork, frames)
        }
        bank?.process(work, frames)
        if (fading) {
            mixFade(frames)
        }
        limiter.process(work, frames)

        for (i in 0 until count) {
            samples[i] = work[i].toFloat()
        }
    }

    private fun syncDesign() {
        val version = designVersion
        if (version == builtVersion) return
        builtVersion = version
        val currentDesign = design
        val next = currentDesign?.let { FilterBank.build(it, sampleRate, channels) }
        val previous = bank
        if (snapNextDesign || previous == null && next == null) {
            bank = next
            fading = false
            fadingFrom = null
            snapNextDesign = false
            return
        }
        if (next != null) next.adoptState(previous)
        fadingFrom = previous
        bank = next
        fading = true
        fadePos = 0
        fadeLength = (sampleRate * FADE_SECONDS).toInt().coerceAtLeast(1)
    }

    private fun mixFade(frames: Int) {
        for (f in 0 until frames) {
            val t = (fadePos.toDouble() / fadeLength).coerceIn(0.0, 1.0)
            val base = f * channels
            for (c in 0 until channels) {
                val i = base + c
                work[i] = fadeWork[i] * (1.0 - t) + work[i] * t
            }
            fadePos++
            if (fadePos >= fadeLength) {
                fading = false
                fadingFrom = null
                return
            }
        }
    }

    private fun ensureWork(count: Int) {
        if (work.size < count) {
            work = DoubleArray(count)
            fadeWork = DoubleArray(count)
        }
    }

    private class FilterBank(
        private val count: Int,
        private val channels: Int,
        private val coefficients: DoubleArray,
        private val gain: Double,
    ) {
        private val state = DoubleArray(count * channels * 4)

        fun process(buffer: DoubleArray, frames: Int) {
            for (k in 0 until count) {
                val o = k * Biquad.Stride
                val b0 = coefficients[o]
                val b1 = coefficients[o + 1]
                val b2 = coefficients[o + 2]
                val a1 = coefficients[o + 3]
                val a2 = coefficients[o + 4]
                for (c in 0 until channels) {
                    val s = (k * channels + c) * 4
                    var x1 = state[s]
                    var x2 = state[s + 1]
                    var y1 = state[s + 2]
                    var y2 = state[s + 3]
                    var i = c
                    for (f in 0 until frames) {
                        val x = buffer[i]
                        val y = b0 * x + b1 * x1 + b2 * x2 - a1 * y1 - a2 * y2
                        x2 = x1
                        x1 = x
                        y2 = y1
                        y1 = y
                        buffer[i] = y
                        i += channels
                    }
                    state[s] = x1
                    state[s + 1] = x2
                    state[s + 2] = y1
                    state[s + 3] = y2
                }
            }
            if (gain != 1.0) {
                for (i in 0 until frames * channels) buffer[i] *= gain
            }
        }

        fun adoptState(previous: FilterBank?) {
            if (previous == null || previous.channels != channels) return
            val shared = minOf(count, previous.count) * channels * 4
            System.arraycopy(previous.state, 0, state, 0, shared)
        }

        fun reset() = state.fill(0.0)

        companion object {
            fun build(eq: ParametricEQ, sampleRate: Int, channels: Int): FilterBank? {
                if (sampleRate <= 0 || channels <= 0) return null
                val bands = eq.bands.filter { Biquad.isAudible(it) && it.frequency < sampleRate / 2.0 }
                val gain = 10.0.pow(eq.preamp / 20.0)
                if (bands.isEmpty() && gain == 1.0) return null
                val coefficients = DoubleArray(bands.size * Biquad.Stride)
                bands.forEachIndexed { index, band ->
                    Biquad.coefficients(band, sampleRate, coefficients, index * Biquad.Stride)
                }
                return FilterBank(bands.size, channels, coefficients, gain)
            }
        }
    }

    companion object {
        private const val FADE_SECONDS = 0.03
    }
}
