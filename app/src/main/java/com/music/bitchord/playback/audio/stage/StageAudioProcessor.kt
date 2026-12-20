package com.music.bitchord.playback.audio.stage

import com.music.bitchord.playback.audio.AudioBlock
import com.music.bitchord.playback.audio.FloatAudioProcessor
import kotlinx.coroutines.flow.MutableStateFlow

/** Shared live readout for `MelodicStageScreen` (updated from the active `StageAudioProcessor`). */
object StageLiveState {
    val levels = FloatArray(StageNative.Kinds)
    val activeOutput = MutableStateFlow(StageOutput.PhoneSpeaker)
}

/**
 * In-place Float32 [FloatAudioProcessor] wrapping `libsoundchord_stage.so`.
 *
 * Bypasses immediately with zero allocations and zero JNI calls when disabled
 * or when `AppVisualTheme.MELODIC_DARK` is not active.
 */
class StageAudioProcessor : FloatAudioProcessor {

    @Volatile
    var params: StageParams = StageParams.Off

    @Volatile
    var themeActive: Boolean = false

    val levels = FloatArray(StageNative.Kinds)

    private var sampleRate: Int = 0
    private var channelCount: Int = 0
    private var handle: Long = 0L
    private var pushed: StageParams? = null
    private var idle: Boolean = true

    val isShaping: Boolean
        get() = themeActive && params.enabled

    override fun configure(sampleRate: Int, channelCount: Int) {
        if (this.sampleRate != sampleRate || this.channelCount != channelCount) {
            release()
            this.sampleRate = sampleRate
            this.channelCount = channelCount
            pushed = null
            idle = true
        }
    }

    override fun process(block: AudioBlock) {
        val frames = block.frameCount
        if (frames <= 0 || sampleRate <= 0 || channelCount !in 2..8) return

        val currentParams = if (themeActive) params else StageParams.Off
        if (channelCount == 2 && idle && !currentParams.enabled) {
            if (handle != 0L) release()
            return
        }

        if (!StageNative.loaded) return
        if (handle == 0L) {
            handle = StageNative.create(sampleRate, channelCount)
            pushed = null
            if (handle == 0L) return
        }

        if (currentParams !== pushed) {
            StageNative.setParams(handle, currentParams.values)
            pushed = currentParams
        }

        idle = StageNative.processFloat(handle, block.samples, frames)
        if (!idle) {
            StageNative.levels(handle, levels)
            System.arraycopy(levels, 0, StageLiveState.levels, 0, StageNative.Kinds)
        } else {
            levels.fill(0f)
            StageLiveState.levels.fill(0f)
            if (!currentParams.enabled && channelCount == 2) {
                release()
            }
        }
    }

    override fun flush() {
        pushed = null
        idle = true
        levels.fill(0f)
        if (handle != 0L) {
            StageNative.clear(handle)
        }
    }

    override fun reset() {
        release()
        sampleRate = 0
        channelCount = 0
        pushed = null
        idle = true
        levels.fill(0f)
    }

    private fun release() {
        if (handle != 0L) {
            StageNative.destroy(handle)
            handle = 0L
        }
    }
}
