package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.SettingsManager
import com.example.model.FloatingPanelSize
import com.example.model.PermissionState
import com.example.model.ThemeMode
import com.example.service.PermissionHelper
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    @Test
    fun `app metadata and permissions initialize cleanly`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        assertEquals("Auto Clicker Pro", context.getString(R.string.app_name))
        assertFalse(PermissionHelper.isAccessibilityEnabled(context))
        val status = PermissionHelper.getStatus(context)
        assertEquals(PermissionState.ACTION_REQUIRED, status.accessibility)
        assertEquals(PermissionState.ACTION_REQUIRED, status.overlay)
    }

    @Test
    fun `settings manager persists updates in DataStore`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val manager = SettingsManager(context, scope)

        manager.update {
            it.copy(
                themeMode = ThemeMode.LIGHT,
                hapticFeedback = false,
                soundFeedback = true,
                panelOpacity = 0.65f,
                panelSize = FloatingPanelSize.COMPACT,
                defaultClickIntervalMs = 120L,
                onboardingCompleted = true
            )
        }
        val persisted = manager.settingsFlow.first { it.onboardingCompleted }
        assertEquals(ThemeMode.LIGHT, persisted.themeMode)
        assertFalse(persisted.hapticFeedback)
        assertTrue(persisted.soundFeedback)
        assertEquals(0.65f, persisted.panelOpacity, 0.001f)
        assertEquals(FloatingPanelSize.COMPACT, persisted.panelSize)
        assertEquals(120L, persisted.defaultClickIntervalMs)
    }
}
