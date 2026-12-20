package com.music.bitchord.playback.audio.stage

import android.content.Context
import java.nio.ByteBuffer
import java.util.concurrent.atomic.AtomicBoolean

/**
 * JNI bridge to `libsoundchord_stage.so` (`app/src/main/cpp/stage`).
 * Native handles are created, used, and destroyed exclusively on the playback thread.
 */
internal object StageNative {

    /** Defers loading `libsoundchord_stage.so` until 3D simulation is actually enabled. */
    val loaded: Boolean by lazy { runCatching { System.loadLibrary("soundchord_stage") }.isSuccess }

    private val hrtfLoaded = AtomicBoolean(false)
    private val hrtfLoading = AtomicBoolean(false)

    /** Parameter array layout matching `stage::Param` in `engine.h`. */
    const val Enabled = 0
    const val Mode = 1
    const val RoomWidth = 2
    const val RoomDepth = 3
    const val RoomHeight = 4
    const val Absorption = 5
    const val Damping = 6
    const val RoomAmount = 7
    const val ListenerX = 8
    const val ListenerY = 9
    const val ListenerZ = 10
    const val ListenerYaw = 11
    const val Master = 12
    const val Objects = 13
    const val ObjectStride = 5

    /** Each sound kind has up to [Copies] instances in the room. */
    const val Copies = 4
    const val Kinds = 6
    const val ObjectCount = Kinds * Copies
    const val ParamCount = Objects + ObjectCount * ObjectStride

    const val ModeHeadphones = 0f
    const val ModeSpeakers = 1f

    fun ensureHrtfLoaded(context: Context) {
        if (hrtfLoaded.get() || !loaded) return
        if (!hrtfLoading.compareAndSet(false, true)) return
        Thread {
            try {
                val bytes = context.applicationContext.assets.open("stage_hrtf.bin").use { it.readBytes() }
                if (loadHrtf(bytes)) {
                    hrtfLoaded.set(true)
                }
            } catch (_: Throwable) {
            } finally {
                hrtfLoading.set(false)
            }
        }.apply {
            name = "stage-hrtf-loader"
            isDaemon = true
        }.start()
    }

    external fun loadHrtf(data: ByteArray): Boolean
    external fun create(sampleRate: Int, channels: Int): Long
    external fun setParams(handle: Long, params: FloatArray)
    external fun process(handle: Long, input: ByteBuffer, inputOffset: Int, output: ByteBuffer, frames: Int): Boolean
    external fun processFloat(handle: Long, samples: FloatArray, frames: Int): Boolean
    external fun levels(handle: Long, out: FloatArray)
    external fun clear(handle: Long)
    external fun destroy(handle: Long)
}
