package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.model.AppSettings
import com.example.model.FloatingPanelSize
import com.example.model.ThemeMode
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import java.io.IOException

private val Context.settingsDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "auto_clicker_settings"
)

class SettingsManager(
    context: Context,
    scope: CoroutineScope
) {
    private val dataStore = context.applicationContext.settingsDataStore

    val settingsFlow = dataStore.data
        .catch { e ->
            if (e is IOException) emit(emptyPreferences()) else throw e
        }
        .map { prefs -> prefs.toAppSettings() }

    val settings: StateFlow<AppSettings> = settingsFlow
        .stateIn(
            scope = scope,
            started = SharingStarted.Eagerly,
            initialValue = AppSettings()
        )

    suspend fun update(transform: (AppSettings) -> AppSettings) {
        dataStore.edit { prefs ->
            val updated = transform(prefs.toAppSettings())
            prefs[KEY_THEME_MODE] = updated.themeMode.name
            prefs[KEY_HAPTIC] = updated.hapticFeedback
            prefs[KEY_SOUND] = updated.soundFeedback
            prefs[KEY_PANEL_OPACITY] = updated.panelOpacity.coerceIn(0.3f, 1.0f)
            prefs[KEY_PANEL_SIZE] = updated.panelSize.name
            prefs[KEY_DEFAULT_INTERVAL] = updated.defaultClickIntervalMs.coerceIn(10L, 60_000L)
            prefs[KEY_DEFAULT_DURATION] = updated.defaultClickDurationMs.coerceIn(10L, 5_000L)
            prefs[KEY_DEFAULT_SWIPE_DURATION] = updated.defaultSwipeDurationMs.coerceIn(50L, 10_000L)
            prefs[KEY_KEEP_SCREEN_ON] = updated.keepScreenOn
            prefs[KEY_ONBOARDING_DONE] = updated.onboardingCompleted
        }
    }

    suspend fun setOnboardingCompleted() {
        update { it.copy(onboardingCompleted = true) }
    }

    suspend fun resetToDefaults(preserveOnboarding: Boolean = true) {
        dataStore.edit { prefs ->
            val onboarding = if (preserveOnboarding) prefs[KEY_ONBOARDING_DONE] ?: false else false
            prefs.clear()
            prefs[KEY_ONBOARDING_DONE] = onboarding
        }
    }

    private fun Preferences.toAppSettings(): AppSettings {
        val defaults = AppSettings()
        return AppSettings(
            themeMode = runCatching {
                ThemeMode.valueOf(this[KEY_THEME_MODE] ?: defaults.themeMode.name)
            }.getOrDefault(defaults.themeMode),
            hapticFeedback = this[KEY_HAPTIC] ?: defaults.hapticFeedback,
            soundFeedback = this[KEY_SOUND] ?: defaults.soundFeedback,
            panelOpacity = (this[KEY_PANEL_OPACITY] ?: defaults.panelOpacity).coerceIn(0.3f, 1.0f),
            panelSize = runCatching {
                FloatingPanelSize.valueOf(this[KEY_PANEL_SIZE] ?: defaults.panelSize.name)
            }.getOrDefault(defaults.panelSize),
            defaultClickIntervalMs = this[KEY_DEFAULT_INTERVAL] ?: defaults.defaultClickIntervalMs,
            defaultClickDurationMs = this[KEY_DEFAULT_DURATION] ?: defaults.defaultClickDurationMs,
            defaultSwipeDurationMs = this[KEY_DEFAULT_SWIPE_DURATION] ?: defaults.defaultSwipeDurationMs,
            keepScreenOn = this[KEY_KEEP_SCREEN_ON] ?: defaults.keepScreenOn,
            onboardingCompleted = this[KEY_ONBOARDING_DONE] ?: defaults.onboardingCompleted
        )
    }

    companion object {
        private val KEY_THEME_MODE = stringPreferencesKey("theme_mode")
        private val KEY_HAPTIC = booleanPreferencesKey("haptic_feedback")
        private val KEY_SOUND = booleanPreferencesKey("sound_feedback")
        private val KEY_PANEL_OPACITY = floatPreferencesKey("panel_opacity")
        private val KEY_PANEL_SIZE = stringPreferencesKey("panel_size")
        private val KEY_DEFAULT_INTERVAL = longPreferencesKey("default_click_interval_ms")
        private val KEY_DEFAULT_DURATION = longPreferencesKey("default_click_duration_ms")
        private val KEY_DEFAULT_SWIPE_DURATION = longPreferencesKey("default_swipe_duration_ms")
        private val KEY_KEEP_SCREEN_ON = booleanPreferencesKey("keep_screen_on")
        private val KEY_ONBOARDING_DONE = booleanPreferencesKey("onboarding_completed")
    }
}
