package com.music.bitchord.playback.crossmix

import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.audio.ForwardingAudioSink
import java.nio.ByteBuffer

/**
 * Reports each audio buffer's presentation timestamp to [CrossmixTransitionAudioProcessor]
 * so beat-synced transition effects stay locked to the track's own clock.
 */
@UnstableApi
class CrossmixClockSink(
    delegate: AudioSink,
    private val processor: CrossmixTransitionAudioProcessor,
) : ForwardingAudioSink(delegate) {

    private var lastTimestampUs = Long.MIN_VALUE

    override fun handleBuffer(
        buffer: ByteBuffer,
        presentationTimeUs: Long,
        encodedAccessUnitCount: Int,
    ): Boolean {
        if (presentationTimeUs != lastTimestampUs) {
            lastTimestampUs = presentationTimeUs
            processor.onInputTimestamp(presentationTimeUs)
        }
        return super.handleBuffer(buffer, presentationTimeUs, encodedAccessUnitCount)
    }

    override fun flush() {
        lastTimestampUs = Long.MIN_VALUE
        super.flush()
    }

    override fun reset() {
        lastTimestampUs = Long.MIN_VALUE
        super.reset()
    }
}
