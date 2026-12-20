package com.music.bitchord.playback.audio.mixer

import com.music.bitchord.playback.audio.AudioBlock
import com.music.bitchord.playback.audio.FloatAudioProcessor

/**
 * In-place Float32 [FloatAudioProcessor] wrapping `libsoundchord_mixer.so`.
 *
 * Bypasses immediately with zero allocations and zero JNI calls when disabled
 * or when `AppVisualTheme.MELODIC_DARK` is not active.
 */
class MixerAudioProcessor : FloatAudioProcessor {

    @Volatile
    var themeActive: Boolean = false

    private var sampleRate: Int = 0
    private var channelCount: Int = 0
    private var handle: Long = 0L

    val isShaping: Boolean
        get() = themeActive && MixerStore.active

    override fun configure(sampleRate: Int, channelCount: Int) {
        if (this.sampleRate != sampleRate || this.channelCount != channelCount) {
            release()
            this.sampleRate = sampleRate
            this.channelCount = channelCount
        }
    }

    override fun process(block: AudioBlock) {
        val frames = block.frameCount
        if (frames <= 0 || sampleRate <= 0 || channelCount !in 1..12) return

        if (!themeActive || !MixerStore.active) {
            if (handle != 0L) release()
            return
        }

        if (!MixerNative.loaded) return
        if (handle == 0L) {
            handle = MixerNative.create(sampleRate, channelCount)
            if (handle == 0L) return
        }

        MixerNative.processFloat(handle, block.samples, frames)
    }

    override fun flush() {
        if (handle != 0L) {
            MixerNative.reset(handle)
        }
    }

    override fun reset() {
        release()
        sampleRate = 0
        channelCount = 0
    }

    private fun release() {
        if (handle != 0L) {
            MixerNative.destroy(handle)
            handle = 0L
        }
    }
}
