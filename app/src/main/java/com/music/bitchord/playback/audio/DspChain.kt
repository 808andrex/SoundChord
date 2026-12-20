package com.music.bitchord.playback.audio

import android.util.Log
import com.music.bitchord.BuildConfig
import com.music.bitchord.playback.EqualizerProcessor
import com.music.bitchord.playback.LoudnessProcessor
import com.music.bitchord.playback.SpatialAudioProcessor
import com.music.bitchord.playback.TransitionFilterProcessor
import com.music.bitchord.playback.audio.parametric.EightDAudioProcessor
import com.music.bitchord.playback.audio.parametric.LoudnessFxProcessor
import com.music.bitchord.playback.audio.parametric.ParametricAudioTap
import com.music.bitchord.playback.audio.parametric.ParametricBiquadProcessor
import com.music.bitchord.playback.audio.parametric.ReverbAudioProcessor
import com.music.bitchord.playback.audio.stage.StageAudioProcessor
import com.music.bitchord.playback.audio.mixer.MixerAudioProcessor
import com.music.bitchord.playback.crossmix.CrossmixTransitionAudioProcessor

/**
 * Composite DSP chain executing BitChord's custom audio processors in their canonical sequence:
 *
 * AudioBlock(Float32) -> SpatialAudioProcessor -> EqualizerProcessor
 *   -> TransitionFilterProcessor -> LoudnessProcessor -> AudioBlock(Float32)
 *
 * Operates purely on in-place Float32 audio blocks without intermediate fixed-point quantization,
 * preserving full dynamic range and headroom.
 *
 * Loudness normalization is the last stage, and per sink on purpose: each
 * player levels the track *it* is playing, so the two sides of a crossfade are
 * each levelled for their own song — see [LoudnessProcessor]. Last because its
 * limiter has to see the signal every other stage has finished shaping.
 * That limiter is also the equaliser's: [EqualizerProcessor] only takes back
 * half of a boost, and while it is shaping the signal the limiter stays on.
 *
 * ## Staying out of the way
 *
 * Every stage here self-bypasses when its own setting is off, returning before
 * it reads a single sample rather than multiplying through by unity. With all
 * three idle the block leaves this class byte-identical to how it arrived,
 * which is what lets [PcmBoundary]'s power-of-two scaling round-trip 16- and
 * 24-bit integers unchanged — see `PrecisionAudioSink.publishOutputExactness`.
 */
class DspChain(
    val spatial: SpatialAudioProcessor = SpatialAudioProcessor(),
    val equalizer: EqualizerProcessor = EqualizerProcessor(),
    val transition: TransitionFilterProcessor = TransitionFilterProcessor(),
    val loudness: LoudnessProcessor = LoudnessProcessor(),
    val parametricEqualizer: ParametricBiquadProcessor = ParametricBiquadProcessor(),
    val eightD: EightDAudioProcessor = EightDAudioProcessor(),
    val reverb: ReverbAudioProcessor = ReverbAudioProcessor(),
    val loudnessFx: LoudnessFxProcessor = LoudnessFxProcessor(),
    val stage: StageAudioProcessor = StageAudioProcessor(),
    val mixer: MixerAudioProcessor = MixerAudioProcessor(),
    val crossmix: CrossmixTransitionAudioProcessor = CrossmixTransitionAudioProcessor(),
) : FloatAudioProcessor {

    private var currentSampleRate: Int = 0
    private var currentChannelCount: Int = 0
    private var processCounter: Long = 0L

    override fun configure(sampleRate: Int, channelCount: Int) {
        this.currentSampleRate = sampleRate
        this.currentChannelCount = channelCount
        spatial.configure(sampleRate, channelCount)
        equalizer.configure(sampleRate, channelCount)
        parametricEqualizer.configure(sampleRate, channelCount)
        eightD.configure(sampleRate, channelCount)
        reverb.configure(sampleRate, channelCount)
        loudnessFx.configure(sampleRate, channelCount)
        stage.configure(sampleRate, channelCount)
        mixer.configure(sampleRate, channelCount)
        crossmix.configureFloat(sampleRate, channelCount)
        transition.configure(sampleRate, channelCount)
        loudness.configure(sampleRate, channelCount)
    }

    fun onInputTimestamp(presentationTimeUs: Long) {
        if (presentationTimeUs != androidx.media3.common.C.TIME_UNSET) {
            crossmix.onInputTimestamp(presentationTimeUs)
        }
    }

    /** A new track has begun gaplessly on this sink; see [LoudnessProcessor.onStreamBoundary]. */
    fun onStreamBoundary() {
        loudness.onStreamBoundary()
    }

    override fun process(block: AudioBlock) {
        if (block.frameCount == 0) return

        if (BuildConfig.DEBUG) {
            processCounter++
            if (processCounter == 1L || processCounter % 500L == 0L) {
                try {
                    val count = processCounter
                    val frames = block.frameCount
                    val sr = currentSampleRate
                    val spatialOn = spatial.enabled
                    val eqOn = equalizer.isEnabled
                    val transitionOn = transition.isFiltering
                    Log.d(
                        TAG,
                        "process() #$count frames=$frames sr=$sr " +
                            "spatial=$spatialOn eq=$eqOn transition=$transitionOn",
                    )
                } catch (_: Throwable) {
                }
            }
        }

        spatial.process(block)
        if (parametricEqualizer.isEnabled) {
            parametricEqualizer.process(block)
        } else {
            equalizer.process(block)
        }
        if (ParametricAudioTap.wanted) {
            ParametricAudioTap.write(
                writer = System.identityHashCode(this),
                samples = block.samples,
                frames = block.frameCount,
                channels = currentChannelCount,
                rate = currentSampleRate,
            )
        }
        eightD.process(block)
        reverb.process(block)
        stage.process(block)
        mixer.process(block)
        loudnessFx.process(block)
        transition.process(block)
        crossmix.processFloatBlock(block.samples, block.frameCount, currentChannelCount, currentSampleRate)
        // The equaliser leaves its overs in place for the stages after it to
        // see; the loudness stage's limiter is what catches whatever survives.
        // Spatial width, transition filtering and echo can all push the mix
        // past full scale; keep the end-of-chain limiter engaged for them too.
        loudness.holdLimiter = dspNeedsLimiter(
            equalizerShaping = equalizer.isShaping || parametricEqualizer.isShaping ||
                eightD.isShaping || reverb.isShaping || stage.isShaping || mixer.isShaping || loudnessFx.isShaping,
            spatialEnabled = spatial.enabled,
            transitionFiltering = transition.isFiltering || !crossmix.idle,
            echoEngaged = transition.isEchoing,
        )

        loudness.process(block)
    }

    @Suppress("DEPRECATION")
    override fun flush() {
        spatial.flush()
        equalizer.flush()
        parametricEqualizer.flush()
        eightD.flush()
        reverb.flush()
        stage.flush()
        mixer.flush()
        loudnessFx.flush()
        transition.flush()
        crossmix.flushFloat()
        loudness.flush()
    }

    override fun reset() {
        processCounter = 0L
        spatial.reset()
        equalizer.reset()
        parametricEqualizer.reset()
        eightD.reset()
        reverb.reset()
        stage.reset()
        mixer.reset()
        loudnessFx.reset()
        transition.reset()
        crossmix.clear()
        loudness.reset()
    }

    companion object {
        private const val TAG = "DspChain"
    }
}

/** Whether any stage can lift the mix past full scale and needs the limiter. */
internal fun dspNeedsLimiter(
    equalizerShaping: Boolean,
    spatialEnabled: Boolean,
    transitionFiltering: Boolean,
    echoEngaged: Boolean,
): Boolean = equalizerShaping || spatialEnabled || transitionFiltering || echoEngaged
