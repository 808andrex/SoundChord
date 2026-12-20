package com.music.bitchord.playback

import android.os.SystemClock
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import com.music.bitchord.data.settings.AppSettings
import com.music.bitchord.data.settings.TransportFadeEffect
import com.music.bitchord.ui.theme.AppVisualTheme
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Smooth pause/play volume fade (with optional Echo or Vinyl Brake layered effect)
 * exclusively active when `AppVisualTheme.MELODIC_DARK` is selected.
 */
@UnstableApi
internal class MelodicTransportFade(
    private val scopeProvider: () -> CoroutineScope,
    private val playerProvider: () -> ExoPlayer?,
    private val filterProvider: () -> TransitionFilterProcessor?,
    private val isCrossfadeBusy: () -> Boolean,
    private val targetVolumeProvider: () -> Float,
    private val baseParametersProvider: () -> PlaybackParameters,
) {
    private var job: Job? = null
    private var phase: Phase = Phase.IDLE

    private enum class Phase { IDLE, PAUSING, RESUMING }

    fun shouldUseFade(): Boolean =
        AppSettings.visualTheme.value == AppVisualTheme.MELODIC_DARK &&
            AppSettings.transportFadeEnabled.value &&
            !isCrossfadeBusy() &&
            !SleepTimer.afterTrack.value

    fun pause(immediatePause: () -> Unit) {
        val player = playerProvider() ?: run {
            immediatePause()
            return
        }
        if (phase == Phase.PAUSING) {
            finishPauseNow(player, immediatePause)
            return
        }
        if (!player.playWhenReady || !shouldUseFade()) {
            cancelAndRestore(player)
            immediatePause()
            return
        }

        job?.cancel()
        phase = Phase.PAUSING
        val durationMs = (AppSettings.transportFadeSeconds.value * 1000f).toLong().coerceIn(500L, 10_000L)
        val effect = AppSettings.transportFadeEffect.value
        val startVol = player.volume.coerceIn(0f, 1f)
        val baseParams = baseParametersProvider()
        val filter = filterProvider()

        job = scopeProvider().launch {
            val startAt = SystemClock.elapsedRealtime()
            if (effect == TransportFadeEffect.ECHO) {
                filter?.setEcho(delaySeconds = 0.25f, send = 0.55f, dry = 1f)
            }
            try {
                while (isActive) {
                    val elapsed = (SystemClock.elapsedRealtime() - startAt).coerceAtLeast(0L)
                    val p = (elapsed.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
                    val eased = p * p * (3f - 2f * p)
                    val vol = startVol * (1f - eased)
                    player.volume = vol
                    if (effect == TransportFadeEffect.ECHO) {
                        filter?.setEcho(delaySeconds = 0.25f, send = 0.55f * (1f - eased * 0.4f), dry = 1f - eased)
                    } else if (effect == TransportFadeEffect.VINYL_BRAKE) {
                        val speed = (baseParams.speed * (1f - 0.72f * (p * p))).coerceAtLeast(0.22f)
                        val pitch = (baseParams.pitch * (1f - 0.65f * (p * p))).coerceAtLeast(0.25f)
                        player.playbackParameters = PlaybackParameters(speed, pitch)
                    }
                    if (p >= 1f) break
                    delay(16L)
                }
            } finally {
                if (phase == Phase.PAUSING) {
                    finishPauseNow(player, immediatePause)
                }
            }
        }
    }

    fun play(immediatePlay: () -> Unit) {
        val player = playerProvider() ?: run {
            immediatePlay()
            return
        }
        val wasPausing = phase == Phase.PAUSING
        job?.cancel()
        phase = Phase.IDLE

        if (!shouldUseFade() || (player.playWhenReady && player.playbackState != Player.STATE_ENDED && !wasPausing)) {
            cancelAndRestore(player)
            immediatePlay()
            return
        }

        val targetVol = targetVolumeProvider()
        val baseParams = baseParametersProvider()
        filterProvider()?.parkEcho()
        player.playbackParameters = baseParams
        val startVol = if (wasPausing) player.volume.coerceIn(0f, targetVol) else 0f
        player.volume = startVol
        immediatePlay()

        phase = Phase.RESUMING
        val durationMs = (AppSettings.transportFadeSeconds.value * 1000f).toLong().coerceIn(500L, 10_000L)
        job = scopeProvider().launch {
            val startAt = SystemClock.elapsedRealtime()
            try {
                while (isActive) {
                    val elapsed = (SystemClock.elapsedRealtime() - startAt).coerceAtLeast(0L)
                    val p = (elapsed.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
                    val eased = p * p * (3f - 2f * p)
                    player.volume = startVol + (targetVol - startVol) * eased
                    if (p >= 1f) break
                    delay(16L)
                }
            } finally {
                if (phase == Phase.RESUMING) {
                    player.volume = targetVolumeProvider()
                    phase = Phase.IDLE
                }
            }
        }
    }

    fun cancelAndRestore(player: ExoPlayer? = playerProvider()) {
        job?.cancel()
        job = null
        phase = Phase.IDLE
        filterProvider()?.parkEcho()
        if (player != null) {
            player.volume = targetVolumeProvider()
            player.playbackParameters = baseParametersProvider()
        }
    }

    private fun finishPauseNow(player: ExoPlayer, immediatePause: () -> Unit) {
        job?.cancel()
        job = null
        phase = Phase.IDLE
        immediatePause()
        filterProvider()?.parkEcho()
        player.playbackParameters = baseParametersProvider()
        player.volume = targetVolumeProvider()
    }
}
