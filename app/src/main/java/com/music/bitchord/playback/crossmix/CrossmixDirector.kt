package com.music.bitchord.playback.crossmix

import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.min

/**
 * Orchestrates CrossMix transitions in Melodic Dark by analyzing both tracks,
 * planning the handover, and rendering the blend across two ExoPlayers (`player` and `spare`).
 */
@UnstableApi
class CrossmixDirector(
    private val scope: CoroutineScope,
    private val host: Host,
    private val analyses: CrossmixAnalysisRepository,
) {
    interface Host {
        val currentPlayer: ExoPlayer
        fun processorFor(player: Player): CrossmixTransitionAudioProcessor?
        /** Prepares the standby player on [index] at [positionMs], paused, with [parameters]. */
        fun createIncoming(index: Int, positionMs: Long, parameters: PlaybackParameters): ExoPlayer?
        /** [incoming] becomes the session's player; [outgoing] continues playing the fading tail. */
        fun promote(incoming: ExoPlayer, outgoing: ExoPlayer)
        /** The outgoing side has finished: stop/clear or release it. */
        fun release(outgoing: ExoPlayer)
        /** A prepared next player that won't be used after all. */
        fun discard(incoming: ExoPlayer)
        /** Why CrossMix can't run right now, or null if clear. */
        fun crossmixBlocker(): String?
        fun nextIndex(): Int
        /** Optional synced lyrics for vocal clash avoidance. */
        suspend fun lyrics(item: MediaItem): String? = null
        /** Listener's own speed and pitch to return to after the mix. */
        fun baseParameters(): PlaybackParameters
        fun onMixingChanged(
            mixing: Boolean,
            beatMs: Float = 500f,
            incomingItem: MediaItem? = null,
            fadeDurationMs: Long = 0L,
        ) {}
        fun onStatus(status: String) {}
        /** Album identifier/title for detecting continuous gapless albums. */
        fun albumOf(index: Int): String?
        fun keepGaplessAlbums(): Boolean
        fun settings(): CrossmixSettings
        fun learnedStartLatencyMs(): Double? = null
        fun onStartLatencyLearned(ms: Double) {}
    }

    private var planningJob: Job? = null
    private var planningKey: String? = null
    private var armed: ExoPlayer? = null
    private var running: Running? = null
    private val retiringJobs = HashSet<Job>()
    private val retiringPlayers = HashSet<ExoPlayer>()
    private var userBaseParameters: PlaybackParameters? = null
    private var lastStatus = ""
    private var testJump = false
    private var selfSeeking = false
    private var startLatencyMs = host.learnedStartLatencyMs() ?: DefaultStartLatencyMs

    private class SpeedRamp(val player: ExoPlayer, val base: PlaybackParameters) {
        var lastSet = base.speed
    }

    private var speedRamp: SpeedRamp? = null
    private var trackSpeedRefused = false

    private fun plannerSettings(): CrossmixSettings = host.settings().let {
        if (trackSpeedRefused) it.copy(stretches = false) else it
    }

    private val wakeSignal = MutableSharedFlow<Unit>(extraBufferCapacity = 1)

    val isTransitioning: Boolean get() = running != null
    val isArmingOrRunning: Boolean get() = running != null || armed != null

    fun nudge() {
        wakeSignal.tryEmit(Unit)
    }

    private fun report(status: String, quietWhileMixing: Boolean = false) {
        android.util.Log.i(Tag, status)
        if (quietWhileMixing && running != null && running?.released == false) return
        if (status == lastStatus) return
        lastStatus = status
        host.onStatus(status)
    }

    private fun clock(ms: Double): String {
        val total = (ms / 1_000).toLong().coerceAtLeast(0L)
        return "%d:%02d".format(total / 60, total % 60)
    }

    private class Running(
        val plan: CrossmixPlan,
        val outgoing: ExoPlayer,
        val incoming: ExoPlayer,
        val outProcessor: CrossmixTransitionAudioProcessor,
        val inProcessor: CrossmixTransitionAudioProcessor,
        val base: PlaybackParameters,
    ) {
        val jobs = ArrayList<Job>()
        var released = false
        var tempoSettled = false
        var lastSetSpeed = 0f
    }

    /** Called whenever the playing song, its position, or its state may have changed. */
    fun schedule() {
        val activeRunning = running
        val player = host.currentPlayer
        val item = player.currentMediaItem ?: return if (activeRunning == null) cancelPending() else Unit
        val duration = player.duration
        if (duration == C.TIME_UNSET) return if (activeRunning == null) cancelPending() else Unit
        val nextIndex = host.nextIndex()
        if (nextIndex == C.INDEX_UNSET) {
            if (activeRunning == null) {
                host.crossmixBlocker()?.let { report(it); return cancelPending() }
                report("Nothing queued after this song")
                cancelPending()
            }
            return
        }
        val next = player.getMediaItemAt(nextIndex)
        if (activeRunning != null) {
            if (activeRunning.incoming !== player) return
            if (!activeRunning.released) return
        }
        host.crossmixBlocker()?.let { reason ->
            report(reason, quietWhileMixing = true)
            return cancelPending()
        }
        if (duration < MinTrackMs) {
            report("This song is too short to mix", quietWhileMixing = true)
            return cancelPending()
        }
        val key = "${item.mediaId}→${next.mediaId}@$nextIndex"
        if (!player.isPlaying && !player.playWhenReady && !testJump && activeRunning == null) return
        if (key == planningKey) return
        cancelPending()
        planningKey = key
        val jump = testJump
        testJump = false
        planningJob = scope.launch { prepareTransition(player, item, next, nextIndex, duration, jump) }
    }

    fun onUserSeek() {
        if (selfSeeking) return
        if (running != null) abortRunning("seek") else { cancelPending(); schedule() }
    }

    fun onItemChanged() {
        if (running != null) abortRunning("item changed") else cancelPending()
    }

    fun onSettingsChanged() {
        cancelPending()
        schedule()
    }

    fun release() {
        cancelPending()
        running?.let { abortRunning("service released") }
        retiringJobs.toList().forEach { it.cancel() }
        retiringJobs.clear()
        val leftover = retiringPlayers.toList()
        retiringPlayers.clear()
        leftover.forEach { runCatching { host.release(it) } }
        userBaseParameters = null
    }

    private fun cancelPending(clearCurrentProcessor: Boolean = true) {
        planningJob?.cancel()
        planningJob = null
        planningKey = null
        restoreSpeed()
        armed?.let { incoming ->
            host.processorFor(incoming)?.clear()
            host.discard(incoming)
        }
        armed = null
        if (clearCurrentProcessor && running == null) {
            host.processorFor(host.currentPlayer)?.clear()
        }
        if (running == null) userBaseParameters = null
    }

    private suspend fun prepareTransition(
        outgoing: ExoPlayer,
        item: MediaItem,
        next: MediaItem,
        nextIndex: Int,
        durationMs: Long,
        testJump: Boolean,
    ) {
        report("Listening to this song and the next one…", quietWhileMixing = true)

        val outLyrics = scope.async { host.lyrics(item) }
        val inLyrics = scope.async { host.lyrics(next) }
        val plan = try {
            val (outAnalysis, inAnalysis) = coroutineScope {
                val outJob = async { analyses.analyze(item, wholeTrack = true) }
                val inJob = async { analyses.analyze(next, wholeTrack = false) }
                outJob.await() to inJob.await()
            }

            if (host.keepGaplessAlbums()) {
                val album = host.albumOf(outgoing.currentMediaItemIndex)
                if (album != null && album == host.albumOf(nextIndex) && outAnalysis != null && inAnalysis != null &&
                    outAnalysis.complete && outAnalysis.trailingSilenceStartMs >= durationMs - SeamlessMs &&
                    inAnalysis.leadingSilenceEndMs <= SeamlessMs
                ) {
                    report("Continuous album: playing straight through", quietWhileMixing = true)
                    return
                }
            }

            val outText = outLyrics.await()
            val inText = inLyrics.await()
            val settings = plannerSettings()
            withContext(Dispatchers.Default) {
                CrossmixPlanner.plan(
                    outgoing = CrossmixTrackInput(item.mediaId, durationMs, outAnalysis, outText),
                    incoming = CrossmixTrackInput(next.mediaId, 0L, inAnalysis, inText),
                    settings = settings,
                )
            }
        } finally {
            outLyrics.cancel()
            inLyrics.cancel()
        }

        val base = running?.base ?: userBaseParameters ?: host.baseParameters().also { userBaseParameters = it }
        report("${plan.displayLabel} at ${clock(plan.outStartMs.toDouble())}", quietWhileMixing = true)

        val firstMoveMs = plan.outMediaAt(min(plan.inStartBeat, 0f))
        val rampMs = if (abs(plan.outSpeed - 1f) > 0.0005f) ceil(abs(plan.outSpeed - 1f) / RampStep) * plan.outBeatMs else 0.0
        if (testJump) {
            if (!stillCurrent(outgoing, item)) return
            val target = (firstMoveMs - ArmLeadMs - rampMs - TestRunUpMs).toLong().coerceAtLeast(0L)
            selfSeeking = true
            try {
                outgoing.seekTo(target)
            } finally {
                selfSeeking = false
            }
            if (!outgoing.playWhenReady) outgoing.play()
        }
        if (outgoing.currentPosition > firstMoveMs - MinArmLeadMs) {
            report("Too close to the transition point to mix this one", quietWhileMixing = true)
            return
        }
        try {
            if (rampMs > 0.0) {
                if (!waitForOutgoing(outgoing, item, (firstMoveMs - ArmLeadMs - rampMs).coerceAtLeast(0.0))) return
                host.crossmixBlocker()?.let { report(it, quietWhileMixing = true); return }
                val prev = running?.takeIf { it.incoming === outgoing }
                if (prev == null || prev.released) {
                    if (prev != null) {
                        running = null
                        prev.jobs.forEach { it.cancel() }
                    }
                    if (!rampOutgoing(outgoing, item, plan, base, firstMoveMs - ArmLeadMs)) return
                }
            }
            prepareAndStart(outgoing, item, nextIndex, plan, base, firstMoveMs)
        } finally {
            if (running?.outgoing !== outgoing) restoreSpeed()
        }
    }

    private suspend fun rampOutgoing(
        outgoing: ExoPlayer,
        item: MediaItem,
        plan: CrossmixPlan,
        base: PlaybackParameters,
        untilMs: Double,
    ): Boolean {
        val ramp = SpeedRamp(outgoing, base).also { speedRamp = it }
        val target = (base.speed * plan.outSpeed).coerceIn(0.5f, 2f)
        val beatsLeft = ((untilMs - outgoing.currentPosition) / plan.outBeatMs).toInt()
        val steps = min(ceil(abs(plan.outSpeed - 1f) / RampStep).toInt(), beatsLeft).coerceAtLeast(1)
        for (index in 0 until steps) {
            if (!stillCurrent(outgoing, item)) return false
            val heard = outgoing.playbackParameters.speed
            if (abs(heard - ramp.lastSet) > 0.0005f) {
                speedRamp = null
                if (abs(heard - base.speed) < 0.0005f && !trackSpeedRefused) {
                    trackSpeedRefused = true
                    planningKey = null
                    schedule()
                }
                return false
            }
            val speed = if (index == steps - 1) target else base.speed + (target - base.speed) * (index + 1) / steps
            outgoing.playbackParameters = PlaybackParameters(speed, base.pitch)
            ramp.lastSet = speed
            if (index < steps - 1 && !waitForOutgoing(outgoing, item, outgoing.currentPosition + plan.outBeatMs)) return false
        }
        return true
    }

    private fun restoreSpeed() {
        val ramp = speedRamp ?: return
        speedRamp = null
        runCatching {
            if (abs(ramp.player.playbackParameters.speed - ramp.lastSet) < 0.0005f) ramp.player.playbackParameters = ramp.base
        }
    }

    private suspend fun prepareAndStart(
        outgoing: ExoPlayer,
        item: MediaItem,
        nextIndex: Int,
        plan: CrossmixPlan,
        base: PlaybackParameters,
        firstMoveMs: Double,
    ) {
        if (!waitForOutgoing(outgoing, item, (firstMoveMs - ArmLeadMs).coerceAtLeast(0.0))) return
        host.crossmixBlocker()?.let { report(it, quietWhileMixing = true); return }
        if (outgoing.currentPosition > firstMoveMs - MinArmLeadMs) {
            report("Too close to the transition point to mix this one", quietWhileMixing = true)
            return
        }
        report("Getting the next song ready for ${plan.displayLabel}…", quietWhileMixing = true)

        val outProcessor = host.processorFor(outgoing)
        if (outProcessor == null || !outProcessor.canRender) {
            report("This song's audio can't be mixed: played through", quietWhileMixing = true)
            return
        }

        val overlapMediaMs = (plan.effectiveLengthBeats + 8) * plan.outBeatMs
        val inRate = plan.inMediaPerBeat / plan.outBeatMs
        val drift = (inRate - plan.inSpeed / plan.outSpeed) * overlapMediaMs
        val initialDelayMs = (BaseDelayMs + max(0.0, drift)).coerceAtMost(400.0)

        val parameters = PlaybackParameters((base.speed * plan.inSpeed).coerceIn(0.25f, 4f), base.pitch)
        val incoming = runCatching { host.createIncoming(nextIndex, plan.inStartMs, parameters) }.getOrNull()
        if (incoming == null) {
            report("Couldn't open standby player for next song", quietWhileMixing = true)
            return
        }
        armed = incoming
        val inProcessor = host.processorFor(incoming) ?: return giveUp(incoming)
        inProcessor.arm(script(plan, CrossmixRole.Incoming, plan.inStartMs.toDouble(), 0L))
        inProcessor.setBeatLockDelay(initialDelayMs)
        var failed = false
        val errorListener = object : Player.Listener {
            override fun onPlayerError(error: PlaybackException) { failed = true }
        }
        incoming.addListener(errorListener)
        incoming.prepare()

        val goDeadline = firstMoveMs - GoMarginMs
        while (incoming.playbackState != Player.STATE_READY || !inProcessor.canRender) {
            if (failed || !stillCurrent(outgoing, item) || outgoing.currentPosition > goDeadline) {
                incoming.removeListener(errorListener)
                return giveUp(incoming)
            }
            delay(40)
        }
        incoming.removeListener(errorListener)

        val gotSpeed = incoming.playbackParameters.speed
        if (abs(gotSpeed - parameters.speed) > SpeedRefusedTolerance) {
            giveUp(incoming)
            if (trackSpeedRefused) return
            trackSpeedRefused = true
            planningKey = null
            schedule()
            return
        }

        val estimatedPlayAt = computePlayAtMs(plan, initialDelayMs, startLatencyMs, base.speed, outProcessor.currentDelayMs)
        if (!waitForOutgoing(outgoing, item, estimatedPlayAt - ArmOutBeforePlayMs, requirePlaying = true)) {
            return giveUp(incoming)
        }

        val prevSession = running?.takeIf { it.incoming === outgoing }
        val preserveChainDsp = prevSession != null
        if (prevSession != null) {
            handoffRunningForNext(prevSession, outgoing, plan, base)
        } else if (abs(plan.outSpeed - 1f) > 0.0005f) {
            val targetSpeed = (base.speed * plan.outSpeed).coerceIn(0.5f, 2f)
            if (abs(outgoing.playbackParameters.speed - targetSpeed) > 0.0005f) {
                outgoing.playbackParameters = PlaybackParameters(targetSpeed, base.pitch)
            }
        }

        val calNanos = if (outgoing.isPlaying) System.nanoTime() else 0L
        outProcessor.arm(
            script(plan, CrossmixRole.Outgoing, outgoing.currentPosition.toDouble(), calNanos),
            preserveDelayAndHistory = preserveChainDsp,
        )

        val playAt = computePlayAtMs(plan, initialDelayMs, startLatencyMs, base.speed, outProcessor.currentDelayMs)
        if (!waitForOutgoing(outgoing, item, playAt, precise = true, requirePlaying = true)) {
            outProcessor.clear()
            return giveUp(incoming)
        }

        armed = null
        val session = Running(plan, outgoing, incoming, outProcessor, inProcessor, base)
        running = session
        speedRamp = null
        planningJob = null
        planningKey = null

        host.promote(incoming, outgoing)
        incoming.play()
        host.onMixingChanged(
            mixing = true,
            beatMs = plan.outBeatMs.toFloat().coerceIn(250f, 1500f),
            incomingItem = incoming.currentMediaItem,
            fadeDurationMs = (plan.outReleaseMs - outgoing.currentPosition).coerceAtLeast(0L),
        )
        report("Mixing · ${plan.displayLabel}")
        session.lastSetSpeed = incoming.playbackParameters.speed

        session.jobs += scope.launch { lockBeat(session) }
        session.jobs += scope.launch { releaseOutgoingWhenDone(session) }
        schedule()
    }

    private fun handoffRunningForNext(
        prev: Running,
        nextOutgoing: ExoPlayer,
        nextPlan: CrossmixPlan,
        base: PlaybackParameters,
    ) {
        running = null
        prev.jobs.forEach { it.cancel() }
        if (!prev.released) {
            prev.released = true
            prev.outProcessor.fadeOutNow()
            retireOutgoing(prev.outgoing)
        }
        val targetSpeed = (base.speed * nextPlan.outSpeed).coerceIn(0.5f, 2f)
        if (abs(nextOutgoing.playbackParameters.speed - targetSpeed) > 0.0005f ||
            abs(nextOutgoing.playbackParameters.pitch - base.pitch) > 0.0005f
        ) {
            nextOutgoing.playbackParameters = PlaybackParameters(targetSpeed, base.pitch)
        }
    }

    private fun retireOutgoing(player: ExoPlayer) {
        retiringPlayers += player
        var jobRef: Job? = null
        val job = scope.launch {
            try {
                delay(90)
            } finally {
                if (retiringPlayers.remove(player)) {
                    runCatching { host.release(player) }
                }
                jobRef?.let { retiringJobs -= it }
            }
        }
        jobRef = job
        retiringJobs += job
    }

    private fun giveUp(incoming: ExoPlayer) {
        armed = null
        host.processorFor(incoming)?.clear()
        host.discard(incoming)
    }

    private suspend fun lockBeat(session: Running) {
        val plan = session.plan
        val errors = ArrayList<Double>()
        var firstCorrection = true
        delay(100)
        while (scope.isActive && running === session) {
            val outgoing = session.outgoing
            val incoming = session.incoming
            if (session.released) break
            var fastLock = firstCorrection
            if (outgoing.isPlaying && incoming.isPlaying) {
                val outHeard = outgoing.currentPosition - session.outProcessor.currentDelayMs
                val inPos = incoming.currentPosition
                val beat = ((outHeard - plan.outStartMs) / plan.outBeatMs).toFloat()
                if (beat > plan.effectiveLengthBeats + 2f) break
                fastLock = firstCorrection || beat < 0f
                val expected = plan.inMediaAt(beat)
                val heard = inPos - session.inProcessor.currentDelayMs
                errors += heard - expected
                val window = if (fastLock) 3 else 5
                if (errors.size >= window) {
                    val median = errors.sorted()[errors.size / 2]
                    errors.clear()
                    if (abs(median) < 600.0) {
                        if (firstCorrection) {
                            startLatencyMs = (startLatencyMs - median * 0.5).coerceIn(20.0, 250.0)
                            host.onStartLatencyLearned(startLatencyMs)
                            firstCorrection = false
                        }
                        if (abs(median) > 2.0) {
                            session.inProcessor.setBeatLockDelay(session.inProcessor.currentDelayMs + median)
                        }
                    }
                }
            } else {
                errors.clear()
                if (session.pausedTogether()) {
                    wakeSignal.first()
                    continue
                }
            }
            delay(if (fastLock) FastLockIntervalMs else LockIntervalMs)
        }
        session.inProcessor.setBeatLockDelay(0.0)
        relaxTempo(session)
    }

    private suspend fun relaxTempo(session: Running) {
        val incoming = session.incoming
        val base = session.base
        val deadline = System.currentTimeMillis() + 90_000L
        while (scope.isActive && !session.inProcessor.idle) {
            if (incoming.currentMediaItemIndex == C.INDEX_UNSET) return
            if (System.currentTimeMillis() > deadline) {
                session.inProcessor.finish()
                delay(1_000)
                break
            }
            delay(500)
        }
        while (scope.isActive) {
            val current = incoming.playbackParameters
            if (abs(current.speed - session.lastSetSpeed) > 0.0005f) break
            val gap = base.speed - current.speed
            if (abs(gap) < 0.0005f) {
                if (current.speed != base.speed || current.pitch != base.pitch) incoming.playbackParameters = base
                break
            }
            val step = gap.coerceIn(-SpeedStep, SpeedStep)
            val nextSpeed = current.speed + step
            incoming.playbackParameters = PlaybackParameters(nextSpeed, base.pitch)
            session.lastSetSpeed = nextSpeed
            delay((8 * session.plan.inMediaPerBeat / max(0.25f, nextSpeed)).toLong().coerceIn(1_000L, 8_000L))
        }
        session.tempoSettled = true
        finishSession(session)
    }

    private fun Running.pausedTogether() = !incoming.playWhenReady && !outgoing.playWhenReady

    private suspend fun releaseOutgoingWhenDone(session: Running) {
        val plan = session.plan
        val outgoing = session.outgoing
        while (scope.isActive && running === session && !session.released) {
            val ended = outgoing.playbackState == Player.STATE_ENDED ||
                outgoing.playbackState == Player.STATE_IDLE ||
                (!outgoing.playWhenReady && outgoing.currentPosition >= plan.outStartMs + plan.effectiveLengthBeats * plan.outBeatMs)
            if (ended || outgoing.currentPosition >= plan.outReleaseMs) break
            if (session.pausedTogether()) wakeSignal.first() else delay(200)
        }
        if (session.released) return
        session.outProcessor.fadeOutNow()
        delay(90)
        if (session.released) return
        session.released = true
        nudge()
        host.release(outgoing)
        if (running === session) {
            host.onMixingChanged(false)
            letIncomingThrough(session)
            report("Mixed with ${plan.displayLabel}")
            finishSession(session)
            if (running === session) schedule()
        }
    }

    private fun letIncomingThrough(session: Running) {
        val processor = session.inProcessor
        val beat = processor.currentBeat
        if (processor.idle || (!beat.isNaN() && beat >= session.plan.effectiveSwapBeat)) return
        processor.finish()
    }

    private fun finishSession(session: Running) {
        if (running !== session) return
        if (!session.released || !session.tempoSettled) return
        running = null
        if (planningJob == null) userBaseParameters = null
        schedule()
    }

    private fun abortRunning(reason: String) {
        val session = running ?: return
        report("Mix stopped early ($reason)")
        running = null
        cancelPending(clearCurrentProcessor = false)
        session.jobs.forEach { it.cancel() }
        host.onMixingChanged(false)
        session.inProcessor.finish()
        if (!session.released) {
            session.outProcessor.fadeOutNow()
            session.released = true
            retireOutgoing(session.outgoing)
        }
        val current = session.incoming.playbackParameters
        if (current.speed != session.base.speed) session.incoming.playbackParameters = session.base
        userBaseParameters = null
        scope.launch { delay(150); schedule() }
    }

    private fun script(plan: CrossmixPlan, role: CrossmixRole, calibrationMs: Double, calibrationNanos: Long) =
        CrossmixTransitionAudioProcessor.Script(
            role = role,
            style = plan.style,
            variation = plan.variation,
            lengthBeats = plan.effectiveLengthBeats,
            anchorMs = if (role == CrossmixRole.Outgoing) plan.outStartMs.toDouble() else plan.inMediaAt(0f),
            mediaPerBeatMs = if (role == CrossmixRole.Outgoing) plan.outBeatMs else plan.inMediaPerBeat,
            musicalBeatMs = if (role == CrossmixRole.Outgoing) plan.outBeatMs else plan.inMediaPerBeat,
            endBeat = if (role == CrossmixRole.Outgoing) plan.effectiveLengthBeats + plan.effectiveTailBeats + 2f else plan.inSettledBeat,
            calibrationMs = calibrationMs,
            calibrationNanos = calibrationNanos,
            yieldAmount = plan.yieldAmount,
            swapBeat = plan.effectiveSwapBeat,
        )

    private fun stillCurrent(player: ExoPlayer, item: MediaItem): Boolean =
        host.currentPlayer === player && player.currentMediaItem?.mediaId == item.mediaId

    private suspend fun waitForOutgoing(
        player: ExoPlayer,
        item: MediaItem,
        targetMs: Double,
        precise: Boolean = false,
        requirePlaying: Boolean = false,
    ): Boolean {
        while (scope.isActive) {
            if (!stillCurrent(player, item)) return false
            val remaining = targetMs - player.currentPosition
            if (remaining <= 0 && (!requirePlaying || player.isPlaying)) return true
            if (!player.isPlaying) {
                wakeSignal.first()
                continue
            }
            val speed = player.playbackParameters.speed.coerceAtLeast(0.25f)
            val wall = remaining / speed
            if (wall > 3_000) {
                withTimeoutOrNull((wall - 2_000).toLong().coerceAtMost(30_000L)) { wakeSignal.first() }
            } else {
                delay(
                    when {
                        wall > 120 -> (wall / 3).toLong().coerceAtLeast(10L)
                        precise -> 2L
                        else -> wall.toLong().coerceAtLeast(1L)
                    },
                )
            }
        }
        return false
    }

    internal companion object {
        const val Tag = "Crossmix"
        const val MinTrackMs = 45_000L
        const val ArmLeadMs = 9_000.0
        const val MinArmLeadMs = 2_500.0
        const val ArmOutBeforePlayMs = 220.0
        const val GoMarginMs = 1_200.0
        const val BaseDelayMs = 60.0
        const val DefaultStartLatencyMs = 70.0
        const val FastLockIntervalMs = 50L
        const val LockIntervalMs = 100L
        const val SpeedStep = 0.004f
        const val RampStep = 0.005f
        const val SpeedRefusedTolerance = 0.002f
        const val SeamlessMs = 400L
        const val TestRunUpMs = 4_000.0

        fun computePlayAtMs(
            plan: CrossmixPlan,
            initialDelayMs: Double,
            startLatencyMs: Double,
            baseSpeed: Float,
            outDelayCompensationMs: Double,
        ): Double =
            plan.outMediaAt(plan.inStartBeat) + outDelayCompensationMs -
                initialDelayMs * plan.outSpeed / plan.inSpeed -
                startLatencyMs * baseSpeed * plan.outSpeed
    }
}
