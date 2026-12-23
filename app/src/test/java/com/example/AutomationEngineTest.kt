package com.example

import com.example.engine.AutomationEngine
import com.example.engine.DispatchResult
import com.example.engine.GestureDispatcher
import com.example.engine.ScreenBounds
import com.example.model.AdvancedTimingConfig
import com.example.model.AutomationMode
import com.example.model.ClickTarget
import com.example.model.EngineStatus
import com.example.model.GesturePoint
import com.example.model.GestureStroke
import com.example.model.MultiTargetProfile
import com.example.model.RecordedGesture
import com.example.model.SessionOutcome
import com.example.model.SessionRecord
import com.example.model.SingleTargetConfig
import com.example.model.SwipePath
import com.example.model.SwipePreset
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.hypot
import kotlin.random.Random

class AutomationEngineTest {

    private class FakeDispatcher(
        var connected: Boolean = true,
        var bounds: ScreenBounds = ScreenBounds(1000, 2000),
        var nextResult: DispatchResult = DispatchResult.COMPLETED
    ) : GestureDispatcher {
        val clicks = mutableListOf<Triple<Float, Float, Long>>()
        val swipes = mutableListOf<List<Float>>()
        val paths = mutableListOf<Pair<List<GesturePoint>, Long>>()

        override fun isConnected(): Boolean = connected
        override fun getScreenBounds(): ScreenBounds = bounds

        override suspend fun dispatchClick(x: Float, y: Float, durationMs: Long): DispatchResult {
            if (!connected) return DispatchResult.UNAVAILABLE
            clicks.add(Triple(x, y, durationMs))
            return nextResult
        }

        override suspend fun dispatchSwipe(
            startX: Float,
            startY: Float,
            endX: Float,
            endY: Float,
            durationMs: Long
        ): DispatchResult {
            if (!connected) return DispatchResult.UNAVAILABLE
            swipes.add(listOf(startX, startY, endX, endY, durationMs.toFloat()))
            return nextResult
        }

        override suspend fun dispatchPath(points: List<GesturePoint>, durationMs: Long): DispatchResult {
            if (!connected) return DispatchResult.UNAVAILABLE
            paths.add(points to durationMs)
            return nextResult
        }
    }

    private suspend fun awaitIdle(engine: AutomationEngine, timeoutMs: Long = 3000L) {
        val start = System.currentTimeMillis()
        while (engine.state.value.status != EngineStatus.IDLE && System.currentTimeMillis() - start < timeoutMs) {
            delay(15L)
        }
    }

    @Test
    fun `single target respects click limit and records session`() = runBlocking {
        val dispatcher = FakeDispatcher()
        val sessions = mutableListOf<SessionRecord>()
        val engine = AutomationEngine(dispatcher, onSessionRecorded = { sessions.add(it) })

        val started = engine.startSingleTarget(
            SingleTargetConfig(x = 300f, y = 400f, intervalMs = 10L, clickDurationMs = 20L, unlimited = false, clickLimit = 5)
        )
        assertTrue(started)
        awaitIdle(engine)

        assertEquals(5, dispatcher.clicks.size)
        assertTrue(dispatcher.clicks.all { it.first == 300f && it.second == 400f && it.third == 20L })
        assertEquals(1, sessions.size)
        assertEquals(SessionOutcome.LIMIT_REACHED, sessions.first().outcome)
        assertEquals(5, sessions.first().actionCount)
        assertEquals(AutomationMode.SINGLE_TARGET, sessions.first().mode)
    }

    @Test
    fun `multi target executes enabled points sequentially and skips disabled`() = runBlocking {
        val dispatcher = FakeDispatcher()
        val sessions = mutableListOf<SessionRecord>()
        val engine = AutomationEngine(dispatcher, onSessionRecorded = { sessions.add(it) })

        val profile = MultiTargetProfile(
            name = "Farm Loop",
            targets = listOf(
                ClickTarget(label = "T1", x = 100f, y = 100f, intervalMs = 10L, enabled = true),
                ClickTarget(label = "T2", x = 200f, y = 200f, intervalMs = 10L, enabled = false),
                ClickTarget(label = "T3", x = 300f, y = 300f, intervalMs = 10L, enabled = true)
            ),
            repeatForever = false,
            repeatCount = 2
        )

        assertTrue(engine.startMultiTarget(profile))
        awaitIdle(engine)

        assertEquals(listOf(100f, 300f, 100f, 300f), dispatcher.clicks.map { it.first })
        assertEquals(SessionOutcome.COMPLETED, sessions.first().outcome)
        assertEquals("Farm Loop", sessions.first().profileName)
    }

    @Test
    fun `auto swipe dispatches exact coordinates and repeats`() = runBlocking {
        val dispatcher = FakeDispatcher()
        val sessions = mutableListOf<SessionRecord>()
        val engine = AutomationEngine(dispatcher, onSessionRecorded = { sessions.add(it) })

        val preset = SwipePreset(
            name = "Feed Scroll",
            paths = listOf(
                SwipePath(startX = 500f, startY = 1500f, endX = 500f, endY = 400f, durationMs = 200L, delayAfterMs = 10L)
            ),
            repeatForever = false,
            repeatCount = 3
        )

        assertTrue(engine.startAutoSwipe(preset))
        awaitIdle(engine)

        assertEquals(3, dispatcher.swipes.size)
        assertEquals(listOf(500f, 1500f, 500f, 400f, 200f), dispatcher.swipes.first())
        assertEquals(SessionOutcome.COMPLETED, sessions.first().outcome)
    }

    @Test
    fun `gesture replay scales coordinates to current screen bounds`() = runBlocking {
        val dispatcher = FakeDispatcher(bounds = ScreenBounds(2000, 1000))
        val engine = AutomationEngine(dispatcher, onSessionRecorded = {})
        val gesture = RecordedGesture(
            name = "Diagonal",
            sourceWidth = 1000,
            sourceHeight = 500,
            repeatCount = 1,
            speedMultiplier = 2.0f,
            strokes = listOf(
                GestureStroke(
                    points = listOf(GesturePoint(100f, 100f), GesturePoint(200f, 200f)),
                    startDelayMs = 0L,
                    durationMs = 200L
                )
            )
        )

        assertTrue(engine.startGestureReplay(gesture))
        awaitIdle(engine)

        assertEquals(1, dispatcher.paths.size)
        val (pts, dur) = dispatcher.paths.first()
        assertEquals(200f, pts[0].x, 0.5f)
        assertEquals(200f, pts[0].y, 0.5f)
        assertEquals(400f, pts[1].x, 0.5f)
        assertEquals(400f, pts[1].y, 0.5f)
        assertEquals(100L, dur)
    }

    @Test
    fun `pause halts clicks, resume continues, and stop terminates immediately`() = runBlocking {
        val dispatcher = FakeDispatcher()
        val sessions = mutableListOf<SessionRecord>()
        val engine = AutomationEngine(dispatcher, onSessionRecorded = { sessions.add(it) })

        assertTrue(
            engine.startSingleTarget(
                SingleTargetConfig(x = 50f, y = 50f, intervalMs = 20L, unlimited = true)
            )
        )
        delay(90L)
        engine.pause()
        assertEquals(EngineStatus.PAUSED, engine.state.value.status)
        val countAtPause = dispatcher.clicks.size
        assertTrue("Expected at least 1 click before pause", countAtPause >= 1)

        delay(120L)
        assertEquals("Clicks must not advance while paused", countAtPause, dispatcher.clicks.size)

        engine.resume()
        assertEquals(EngineStatus.RUNNING, engine.state.value.status)
        delay(90L)
        assertTrue("Clicks must resume after resume()", dispatcher.clicks.size > countAtPause)

        engine.stop()
        awaitIdle(engine)
        assertEquals(EngineStatus.IDLE, engine.state.value.status)
        val countAtStop = dispatcher.clicks.size
        delay(80L)
        assertEquals("Clicks must not fire after stop()", countAtStop, dispatcher.clicks.size)
        assertEquals(SessionOutcome.STOPPED, sessions.last().outcome)
    }

    @Test
    fun `rejects duplicate sessions and disconnected service`() = runBlocking {
        val disconnected = FakeDispatcher(connected = false)
        val eng1 = AutomationEngine(disconnected, onSessionRecorded = {})
        assertFalse(eng1.startSingleTarget(SingleTargetConfig()))
        assertTrue(eng1.state.value.lastError != null)

        val connected = FakeDispatcher(connected = true)
        val eng2 = AutomationEngine(connected, onSessionRecorded = {})
        assertTrue(eng2.startSingleTarget(SingleTargetConfig(intervalMs = 50L, unlimited = true)))
        assertFalse("Duplicate start must be rejected", eng2.startSingleTarget(SingleTargetConfig()))
        eng2.stop()
        awaitIdle(eng2)
    }

    @Test
    fun `random position jitter stays within configured radius and screen bounds`() = runBlocking {
        val dispatcher = FakeDispatcher(bounds = ScreenBounds(1000, 1000))
        val engine = AutomationEngine(dispatcher, onSessionRecorded = {}, random = Random(42))
        engine.startSingleTarget(
            SingleTargetConfig(
                x = 10f,
                y = 500f,
                intervalMs = 10L,
                unlimited = false,
                clickLimit = 25,
                timing = AdvancedTimingConfig(randomPositionRadiusPx = 40)
            )
        )
        awaitIdle(engine)
        assertEquals(25, dispatcher.clicks.size)
        dispatcher.clicks.forEach { (cx, cy, _) ->
            assertTrue("cx out of bounds: $cx", cx in 0f..999f)
            assertTrue("cy out of bounds: $cy", cy in 0f..999f)
            assertTrue("exceeded radius", hypot((cx - 10f).toDouble(), (cy - 500f).toDouble()) <= 40.5)
        }
    }
}
