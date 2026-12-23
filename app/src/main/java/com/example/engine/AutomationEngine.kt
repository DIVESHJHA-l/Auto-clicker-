package com.example.engine

import com.example.model.AdvancedTimingConfig
import com.example.model.AutomationMode
import com.example.model.EngineState
import com.example.model.EngineStatus
import com.example.model.GesturePoint
import com.example.model.MultiTargetProfile
import com.example.model.RecordedGesture
import com.example.model.SessionOutcome
import com.example.model.SessionRecord
import com.example.model.SingleTargetConfig
import com.example.model.SwipePreset
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.coroutines.CoroutineContext
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToLong
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

/**
 * Core coroutine-driven touch automation engine supporting single-target, multi-target,
 * auto-swipe, and recorded gesture replay with pause/resume, countdown, random jitter,
 * auto-stop timer, immediate cancellation, and duplicate-session protection.
 */
class AutomationEngine(
    private val dispatcher: GestureDispatcher,
    private val onSessionRecorded: (SessionRecord) -> Unit,
    private val feedback: FeedbackPlayer = NoOpFeedbackPlayer,
    private val clockMs: () -> Long = { System.currentTimeMillis() },
    private val random: Random = Random.Default,
    coroutineContext: CoroutineContext = Dispatchers.Default
) {
    private val engineScope = CoroutineScope(SupervisorJob() + coroutineContext)
    private val _state = MutableStateFlow(EngineState())
    val state: StateFlow<EngineState> = _state.asStateFlow()

    private val pausedFlow = MutableStateFlow(false)

    @Volatile
    private var activeJob: Job? = null

    @Volatile
    private var timerJob: Job? = null

    @Volatile
    private var stopReason: SessionOutcome = SessionOutcome.STOPPED

    private val startLock = Any()

    fun startSingleTarget(config: SingleTargetConfig, profileName: String = "Single Target"): Boolean {
        return launchSession(
            mode = AutomationMode.SINGLE_TARGET,
            profileName = profileName,
            timing = config.timing
        ) { ctx ->
            var done = 0
            while (coroutineContextActive() && (config.unlimited || done < config.clickLimit)) {
                awaitIfPaused()
                if (!dispatcher.isConnected()) {
                    throw ServiceDisconnectedException()
                }
                val (tx, ty) = applyJitter(config.x, config.y, config.timing.randomPositionRadiusPx)
                val result = dispatcher.dispatchClick(tx, ty, config.clickDurationMs.coerceIn(10L, 10_000L))
                if (handleDispatchResult(result, targetId = SINGLE_TARGET_ID, index = 0)) {
                    done++
                }
                if (!config.unlimited && done >= config.clickLimit) {
                    ctx.naturalOutcome = SessionOutcome.LIMIT_REACHED
                    break
                }
                val waitMs = jitterInterval(config.intervalMs, config.timing.randomIntervalMs)
                pausableDelay(waitMs)
            }
        }
    }

    fun startMultiTarget(profile: MultiTargetProfile): Boolean {
        val enabledTargets = profile.targets.filter { it.enabled }
        if (enabledTargets.isEmpty()) {
            reportError("Add or enable at least one click target before starting.")
            return false
        }
        return launchSession(
            mode = AutomationMode.MULTI_TARGET,
            profileName = profile.name,
            timing = profile.timing
        ) { ctx ->
            var cycles = 0
            while (coroutineContextActive() && (profile.repeatForever || cycles < profile.repeatCount)) {
                for ((idx, target) in enabledTargets.withIndex()) {
                    awaitIfPaused()
                    if (!dispatcher.isConnected()) {
                        throw ServiceDisconnectedException()
                    }
                    val (tx, ty) = applyJitter(target.x, target.y, profile.timing.randomPositionRadiusPx)
                    val result = dispatcher.dispatchClick(tx, ty, target.clickDurationMs.coerceIn(10L, 10_000L))
                    handleDispatchResult(result, targetId = target.id, index = idx)

                    val isLastInFinalCycle = !profile.repeatForever &&
                        cycles + 1 >= profile.repeatCount &&
                        idx == enabledTargets.lastIndex
                    if (!isLastInFinalCycle) {
                        val waitMs = jitterInterval(target.intervalMs, profile.timing.randomIntervalMs)
                        pausableDelay(waitMs)
                    }
                }
                cycles++
                _state.update { it.copy(completedCycles = cycles) }
            }
            if (!profile.repeatForever && cycles >= profile.repeatCount) {
                ctx.naturalOutcome = SessionOutcome.COMPLETED
            }
        }
    }

    fun startAutoSwipe(preset: SwipePreset): Boolean {
        val enabledPaths = preset.paths.filter { it.enabled }
        if (enabledPaths.isEmpty()) {
            reportError("Add or enable at least one swipe path before starting.")
            return false
        }
        return launchSession(
            mode = AutomationMode.AUTO_SWIPE,
            profileName = preset.name,
            timing = preset.timing
        ) { ctx ->
            var cycles = 0
            while (coroutineContextActive() && (preset.repeatForever || cycles < preset.repeatCount)) {
                for ((idx, path) in enabledPaths.withIndex()) {
                    awaitIfPaused()
                    if (!dispatcher.isConnected()) {
                        throw ServiceDisconnectedException()
                    }
                    val (sx, sy) = applyJitter(path.startX, path.startY, preset.timing.randomPositionRadiusPx)
                    val (ex, ey) = applyJitter(path.endX, path.endY, preset.timing.randomPositionRadiusPx)
                    val result = dispatcher.dispatchSwipe(
                        startX = sx,
                        startY = sy,
                        endX = ex,
                        endY = ey,
                        durationMs = path.durationMs.coerceIn(50L, 10_000L)
                    )
                    handleDispatchResult(result, targetId = path.id, index = idx)

                    val isLastInFinalCycle = !preset.repeatForever &&
                        cycles + 1 >= preset.repeatCount &&
                        idx == enabledPaths.lastIndex
                    if (!isLastInFinalCycle) {
                        val waitMs = jitterInterval(path.delayAfterMs, preset.timing.randomIntervalMs)
                        pausableDelay(waitMs)
                    }
                }
                cycles++
                _state.update { it.copy(completedCycles = cycles) }
            }
            if (!preset.repeatForever && cycles >= preset.repeatCount) {
                ctx.naturalOutcome = SessionOutcome.COMPLETED
            }
        }
    }

    fun startGestureReplay(
        gesture: RecordedGesture,
        timing: AdvancedTimingConfig = AdvancedTimingConfig()
    ): Boolean {
        if (gesture.strokes.isEmpty()) {
            reportError("This gesture has no strokes to replay.")
            return false
        }
        return launchSession(
            mode = AutomationMode.GESTURE_REPLAY,
            profileName = gesture.name,
            timing = timing
        ) { ctx ->
            val bounds = dispatcher.getScreenBounds()
            val scaleX = if (gesture.sourceWidth > 0 && bounds.width > 0) {
                bounds.width.toFloat() / gesture.sourceWidth.toFloat()
            } else 1f
            val scaleY = if (gesture.sourceHeight > 0 && bounds.height > 0) {
                bounds.height.toFloat() / gesture.sourceHeight.toFloat()
            } else 1f
            val speed = gesture.speedMultiplier.coerceIn(0.25f, 4.0f)
            val ordered = gesture.strokes.sortedBy { it.startDelayMs }

            var cycles = 0
            while (coroutineContextActive() && (gesture.repeatForever || cycles < gesture.repeatCount)) {
                var previousEndMs = 0L
                for ((idx, stroke) in ordered.withIndex()) {
                    awaitIfPaused()
                    val gapMs = ((stroke.startDelayMs - previousEndMs).coerceAtLeast(0L) / speed).roundToLong()
                    if (gapMs > 0L) {
                        pausableDelay(gapMs)
                    }
                    awaitIfPaused()
                    if (!dispatcher.isConnected()) {
                        throw ServiceDisconnectedException()
                    }
                    val scaledPoints = stroke.points.map { pt ->
                        val (jx, jy) = applyJitter(pt.x * scaleX, pt.y * scaleY, timing.randomPositionRadiusPx)
                        GesturePoint(jx, jy, pt.offsetMs)
                    }
                    val scaledDuration = (stroke.durationMs / speed).roundToLong().coerceIn(25L, 59_000L)
                    val result = dispatcher.dispatchPath(scaledPoints, scaledDuration)
                    handleDispatchResult(result, targetId = "${gesture.id}_$idx", index = idx)
                    previousEndMs = stroke.startDelayMs + stroke.durationMs
                }
                cycles++
                _state.update { it.copy(completedCycles = cycles) }
                if (gesture.repeatForever || cycles < gesture.repeatCount) {
                    pausableDelay(gesture.loopDelayMs.coerceAtLeast(50L))
                }
            }
            if (!gesture.repeatForever && cycles >= gesture.repeatCount) {
                ctx.naturalOutcome = SessionOutcome.COMPLETED
            }
        }
    }

    fun pause() {
        val current = _state.value.status
        if (current == EngineStatus.RUNNING) {
            pausedFlow.value = true
            _state.update { it.copy(status = EngineStatus.PAUSED) }
        }
    }

    fun resume() {
        val current = _state.value.status
        if (current == EngineStatus.PAUSED) {
            pausedFlow.value = false
            _state.update { it.copy(status = EngineStatus.RUNNING) }
        }
    }

    fun togglePauseResume() {
        when (_state.value.status) {
            EngineStatus.RUNNING -> pause()
            EngineStatus.PAUSED -> resume()
            else -> Unit
        }
    }

    fun stop(reason: SessionOutcome = SessionOutcome.STOPPED) {
        synchronized(startLock) {
            stopReason = reason
            pausedFlow.value = false
            val job = activeJob
            if (job != null && job.isActive) {
                _state.update { it.copy(status = EngineStatus.STOPPING) }
                timerJob?.cancel()
                job.cancel(CancellationException("Stopped: ${reason.name}"))
            } else {
                timerJob?.cancel()
                _state.update {
                    it.copy(
                        status = EngineStatus.IDLE,
                        countdownRemainingSec = 0,
                        currentTargetIndex = -1,
                        remainingAutoStopMs = null
                    )
                }
            }
        }
    }

    fun clearError() {
        _state.update { it.copy(lastError = null) }
    }

    fun onAccessibilityDisconnected() {
        if (_state.value.isActive) {
            reportError("Accessibility Service disconnected. Automation stopped safely.")
            stop(SessionOutcome.INTERRUPTED)
        }
    }

    private fun reportError(message: String) {
        _state.update { it.copy(lastError = message) }
    }

    private class SessionContext {
        var naturalOutcome: SessionOutcome = SessionOutcome.STOPPED
    }

    private class ServiceDisconnectedException : RuntimeException("Accessibility Service unavailable")

    private fun launchSession(
        mode: AutomationMode,
        profileName: String,
        timing: AdvancedTimingConfig,
        block: suspend (SessionContext) -> Unit
    ): Boolean {
        synchronized(startLock) {
            if (activeJob?.isActive == true || _state.value.isActive) {
                return false
            }
            if (!dispatcher.isConnected()) {
                reportError("Enable the Accessibility Service to start automation.")
                return false
            }
            pausedFlow.value = false
            stopReason = SessionOutcome.STOPPED
            val startedAt = clockMs()
            val autoStopMs = timing.autoStopTotalMs
            val initialStatus = if (timing.countdownSeconds > 0) EngineStatus.COUNTDOWN else EngineStatus.RUNNING
            _state.value = EngineState(
                status = initialStatus,
                activeMode = mode,
                activeProfileName = profileName,
                completedActions = 0,
                interruptedActions = 0,
                completedCycles = 0,
                currentTargetIndex = -1,
                countdownRemainingSec = timing.countdownSeconds,
                elapsedMs = 0L,
                remainingAutoStopMs = autoStopMs.takeIf { it > 0L },
                lastError = null
            )

            val sessionCtx = SessionContext()
            val job = engineScope.launch {
                var finalOutcome: SessionOutcome = SessionOutcome.STOPPED
                var activeRunMs = 0L
                var lastTickMs = clockMs()
                try {
                    // Countdown before starting
                    if (timing.countdownSeconds > 0) {
                        for (sec in timing.countdownSeconds downTo 1) {
                            _state.update {
                                it.copy(status = EngineStatus.COUNTDOWN, countdownRemainingSec = sec)
                            }
                            delay(1000L)
                        }
                    }

                    // Initial execution delay
                    if (timing.executionDelayMs > 0L) {
                        _state.update { it.copy(status = EngineStatus.COUNTDOWN, countdownRemainingSec = 0) }
                        delay(timing.executionDelayMs)
                    }

                    lastTickMs = clockMs()
                    _state.update {
                        it.copy(
                            status = EngineStatus.RUNNING,
                            countdownRemainingSec = 0
                        )
                    }
                    feedback.onSessionStarted()

                    // Start lightweight elapsed + auto-stop tracker
                    timerJob = engineScope.launch {
                        while (isActive) {
                            delay(250L)
                            val now = clockMs()
                            val delta = (now - lastTickMs).coerceAtLeast(0L)
                            lastTickMs = now
                            if (!pausedFlow.value && _state.value.status == EngineStatus.RUNNING) {
                                activeRunMs += delta
                                val remaining = if (autoStopMs > 0L) {
                                    (autoStopMs - activeRunMs).coerceAtLeast(0L)
                                } else null
                                _state.update {
                                    it.copy(elapsedMs = activeRunMs, remainingAutoStopMs = remaining)
                                }
                                if (autoStopMs > 0L && activeRunMs >= autoStopMs) {
                                    stop(SessionOutcome.TIMER_EXPIRED)
                                    break
                                }
                            }
                        }
                    }

                    block(sessionCtx)
                    finalOutcome = sessionCtx.naturalOutcome
                } catch (_: ServiceDisconnectedException) {
                    finalOutcome = SessionOutcome.INTERRUPTED
                    reportError("Accessibility Service became unavailable. Session stopped.")
                } catch (_: CancellationException) {
                    finalOutcome = stopReason
                } catch (e: Throwable) {
                    finalOutcome = SessionOutcome.INTERRUPTED
                    reportError(e.message ?: "Unexpected error during automation.")
                } finally {
                    timerJob?.cancel()
                    timerJob = null
                    val snapshot = _state.value
                    val totalDuration = maxOf(activeRunMs, (clockMs() - startedAt).coerceAtLeast(0L))
                    if (snapshot.completedActions > 0 || finalOutcome == SessionOutcome.COMPLETED ||
                        finalOutcome == SessionOutcome.TIMER_EXPIRED ||
                        finalOutcome == SessionOutcome.LIMIT_REACHED
                    ) {
                        onSessionRecorded(
                            SessionRecord(
                                mode = mode,
                                profileName = profileName.ifBlank { mode.label },
                                actionCount = snapshot.completedActions,
                                interruptedCount = snapshot.interruptedActions,
                                durationMs = totalDuration,
                                startedAtMs = startedAt,
                                outcome = finalOutcome
                            )
                        )
                    }
                    feedback.onSessionStopped()
                    pausedFlow.value = false
                    synchronized(startLock) {
                        activeJob = null
                    }
                    _state.update {
                        it.copy(
                            status = EngineStatus.IDLE,
                            countdownRemainingSec = 0,
                            currentTargetIndex = -1,
                            remainingAutoStopMs = null,
                            elapsedMs = totalDuration
                        )
                    }
                }
            }
            activeJob = job
            return true
        }
    }

    private fun handleDispatchResult(result: DispatchResult, targetId: String, index: Int): Boolean {
        return when (result) {
            DispatchResult.COMPLETED -> {
                feedback.onActionDispatched()
                _state.update {
                    it.copy(
                        completedActions = it.completedActions + 1,
                        currentTargetIndex = index,
                        lastPulseTargetId = targetId,
                        lastPulseTimestampMs = clockMs()
                    )
                }
                true
            }
            DispatchResult.CANCELLED -> {
                _state.update {
                    it.copy(
                        interruptedActions = it.interruptedActions + 1,
                        currentTargetIndex = index
                    )
                }
                false
            }
            DispatchResult.UNAVAILABLE -> {
                throw ServiceDisconnectedException()
            }
        }
    }

    private suspend fun awaitIfPaused() {
        if (pausedFlow.value) {
            pausedFlow.first { !it }
        }
    }

    private suspend fun pausableDelay(totalMs: Long) {
        var remaining = totalMs.coerceAtLeast(0L)
        val chunk = 50L
        while (remaining > 0L && coroutineContextActive()) {
            awaitIfPaused()
            val step = minOf(remaining, chunk)
            delay(step)
            if (!pausedFlow.value) {
                remaining -= step
            }
        }
    }

    private suspend fun coroutineContextActive(): Boolean = currentCoroutineContext().isActive

    private fun jitterInterval(baseMs: Long, jitterMs: Long): Long {
        val safeBase = baseMs.coerceAtLeast(10L)
        if (jitterMs <= 0L) return safeBase
        val offset = random.nextLong(-jitterMs, jitterMs + 1L)
        return (safeBase + offset).coerceAtLeast(10L)
    }

    private fun applyJitter(x: Float, y: Float, radiusPx: Int): Pair<Float, Float> {
        val bounds = dispatcher.getScreenBounds()
        val maxX = (bounds.width - 1).coerceAtLeast(1).toFloat()
        val maxY = (bounds.height - 1).coerceAtLeast(1).toFloat()
        if (radiusPx <= 0) {
            return x.coerceIn(0f, maxX) to y.coerceIn(0f, maxY)
        }
        val angle = random.nextDouble() * 2.0 * PI
        val dist = sqrt(random.nextDouble()) * radiusPx
        val nx = (x + cos(angle) * dist).toFloat().coerceIn(0f, maxX)
        val ny = (y + sin(angle) * dist).toFloat().coerceIn(0f, maxY)
        return nx to ny
    }

    companion object {
        const val SINGLE_TARGET_ID = "single_target"
    }
}
