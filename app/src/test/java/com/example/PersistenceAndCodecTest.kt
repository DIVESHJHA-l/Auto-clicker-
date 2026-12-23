package com.example

import com.example.data.ClickManager
import com.example.data.GestureRecorder
import com.example.data.HistoryManager
import com.example.data.JsonCodec
import com.example.data.SwipeManager
import com.example.model.AppBackup
import com.example.model.AppSettings
import com.example.model.AutomationMode
import com.example.model.FloatingPanelSize
import com.example.model.SessionOutcome
import com.example.model.SessionRecord
import com.example.model.ThemeMode
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class PersistenceAndCodecTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun `click manager persists single and multi profiles across restart`() = runBlocking {
        val dir = tempFolder.newFolder("clicks")
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)

        val manager1 = ClickManager(dir, scope)
        manager1.updateSingleConfig { it.copy(x = 777f, y = 888f, intervalMs = 150L, unlimited = false, clickLimit = 42) }
        manager1.createMultiProfile("Gaming Burst")
        manager1.addTargetToActiveProfile(123f, 456f, 220L, 60L)
        delay(200L)

        // Simulate app restart with fresh manager reading same folder
        val manager2 = ClickManager(dir, scope)
        assertEquals(777f, manager2.state.value.singleConfig.x, 0.01f)
        assertEquals(150L, manager2.state.value.singleConfig.intervalMs)
        assertEquals(42, manager2.state.value.singleConfig.clickLimit)
        assertEquals("Gaming Burst", manager2.state.value.activeMultiProfile.name)
        assertEquals(2, manager2.state.value.activeMultiProfile.targets.size)
    }

    @Test
    fun `gesture capture session records, undoes, and persists strokes`() = runBlocking {
        val dir = tempFolder.newFolder("gestures")
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)

        val session = GestureRecorder.CaptureSession()
        session.onDown(100f, 100f, 1000L)
        session.onMove(150f, 160f, 1050L)
        session.onMove(250f, 300f, 1120L)
        session.onUp(260f, 310f, 1150L)

        session.onDown(400f, 400f, 1500L)
        session.onUp(402f, 401f, 1540L)
        assertEquals(2, session.strokes.size)
        assertTrue(session.strokes[1].isTap)

        assertTrue(session.undoLast())
        assertEquals(1, session.strokes.size)

        val recorder1 = GestureRecorder(dir, scope)
        val saved = recorder1.saveRecording("Swipe Macro", session.strokes, 1080, 2400)
        assertNotNull(saved)
        delay(200L)

        val recorder2 = GestureRecorder(dir, scope)
        assertEquals(1, recorder2.recordings.value.size)
        assertEquals("Swipe Macro", recorder2.recordings.value.first().name)
    }

    @Test
    fun `history manager computes accurate stats and backup round-trips cleanly`() = runBlocking {
        val dir = tempFolder.newFolder("history")
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val history = HistoryManager(dir, scope)

        history.recordSession(
            SessionRecord(
                mode = AutomationMode.SINGLE_TARGET,
                profileName = "Single",
                actionCount = 120,
                durationMs = 10_000L,
                startedAtMs = 1_700_000_000_000L,
                outcome = SessionOutcome.STOPPED
            )
        )
        history.recordSession(
            SessionRecord(
                mode = AutomationMode.AUTO_SWIPE,
                profileName = "Scroll",
                actionCount = 30,
                durationMs = 20_000L,
                startedAtMs = 1_700_000_100_000L,
                outcome = SessionOutcome.COMPLETED
            )
        )
        delay(200L)

        val stats = history.computeStats()
        assertEquals(150L, stats.totalActions)
        assertEquals(2, stats.totalSessions)
        assertEquals(15_000L, stats.averageDurationMs)

        val clicks = ClickManager(tempFolder.newFolder("c2"), scope)
        val swipes = SwipeManager(tempFolder.newFolder("s2"), scope)
        val backup = AppBackup(
            settings = AppSettings(themeMode = ThemeMode.LIGHT, panelOpacity = 0.72f, panelSize = FloatingPanelSize.LARGE),
            singleConfig = clicks.state.value.singleConfig,
            multiProfiles = clicks.state.value.multiProfiles,
            swipePresets = swipes.state.value.presets,
            recordedGestures = emptyList()
        )
        val encoded = JsonCodec.encodeBackup(backup)
        val decoded = JsonCodec.decodeBackup(encoded, AppSettings())
        assertEquals(ThemeMode.LIGHT, decoded.settings.themeMode)
        assertEquals(0.72f, decoded.settings.panelOpacity, 0.001f)
        assertEquals(FloatingPanelSize.LARGE, decoded.settings.panelSize)
    }
}
