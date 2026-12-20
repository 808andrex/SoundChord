package com.music.bitchord.playback.audio.parametric

import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.log2
import kotlin.math.max

/**
 * Lookahead peak limiter that prevents digital clipping on boosted EQ curves
 * without introducing audible pumping on bass cycles.
 */
class PeakLimiter {

    var latencyFrames = 0
        private set

    private var channels = 0
    private var window = 0
    private var holdFrames = 0
    private var releaseStep = 0.0

    private var delay = DoubleArray(0)
    private var delayPos = 0

    private var minGain = DoubleArray(0)
    private var minFrame = LongArray(0)
    private var minHead = 0
    private var minSize = 0

    private var held = DoubleArray(0)
    private var heldPos = 0
    private var heldSum = 0.0
    private var heldOnes = 0

    private var envelope = 1.0
    private var holdLeft = 0
    private var frame = 0L

    val isResting: Boolean
        get() = envelope >= 1.0 - SETTLED && heldOnes == window

    fun configure(sampleRate: Int, channels: Int) {
        this.channels = channels.coerceAtLeast(1)
        latencyFrames = (sampleRate * LOOKAHEAD_SECONDS).toInt().coerceAtLeast(1)
        window = latencyFrames + 1
        holdFrames = (sampleRate * HOLD_SECONDS).toInt()
        releaseStep = 1.0 - exp(-1.0 / (RELEASE_SECONDS * sampleRate.coerceAtLeast(1)))
        delay = DoubleArray(latencyFrames * this.channels)
        minGain = DoubleArray(window)
        minFrame = LongArray(window)
        held = DoubleArray(window)
        reset()
    }

    fun reset() {
        delay.fill(0.0)
        delayPos = 0
        minHead = 0
        minSize = 0
        held.fill(1.0)
        heldPos = 0
        heldSum = window.toDouble()
        heldOnes = window
        envelope = 1.0
        holdLeft = 0
        frame = 0L
    }

    fun process(buffer: DoubleArray, frames: Int) {
        if (channels <= 0 || latencyFrames <= 0) return
        for (f in 0 until frames) {
            val base = f * channels
            var peak = 0.0
            for (c in 0 until channels) {
                val a = abs(buffer[base + c])
                if (a > peak) peak = a
            }
            val needed = if (peak > CEILING) CEILING / peak else 1.0
            if (needed < envelope) {
                envelope = needed
                holdLeft = holdFrames
            } else if (holdLeft > 0) {
                holdLeft--
            } else if (envelope < 1.0) {
                envelope += (1.0 - envelope) * releaseStep
                if (envelope > 1.0 - SETTLED) envelope = 1.0
            }

            val dip = lowestInWindow(envelope)
            val gain = smooth(dip)

            for (c in 0 until channels) {
                val idx = base + c
                val delayed = delay[delayPos]
                delay[delayPos] = buffer[idx]
                delayPos = if (delayPos + 1 == delay.size) 0 else delayPos + 1
                buffer[idx] = delayed * gain
            }
            frame++
        }
    }

    private fun lowestInWindow(value: Double): Double {
        while (minSize > 0 && minFrame[minHead] <= frame - window) {
            minHead = if (minHead + 1 == window) 0 else minHead + 1
            minSize--
        }
        while (minSize > 0) {
            var back = minHead + minSize - 1
            if (back >= window) back -= window
            if (minGain[back] < value) break
            minSize--
        }
        var slot = minHead + minSize
        if (slot >= window) slot -= window
        minGain[slot] = value
        minFrame[slot] = frame
        minSize++
        return minGain[minHead]
    }

    private fun smooth(gain: Double): Double {
        val oldest = held[heldPos]
        if (oldest == 1.0) heldOnes--
        if (gain == 1.0) heldOnes++
        heldSum += gain - oldest
        held[heldPos] = gain
        heldPos = if (heldPos + 1 == window) 0 else heldPos + 1
        if (heldOnes == window) {
            heldSum = window.toDouble()
            return 1.0
        }
        return heldSum / window
    }

    companion object {
        private const val LOOKAHEAD_SECONDS = 0.005
        private const val HOLD_SECONDS = 0.025
        private const val RELEASE_SECONDS = 0.15
        private const val CEILING = 1.0
        private const val SETTLED = 1e-6
        private const val BOOST_ROOM_DB = 4.0

        fun boostRoomDb(frequency: Double): Double =
            BOOST_ROOM_DB + 3.0 * max(0.0, log2(frequency / 1000.0))
    }
}
