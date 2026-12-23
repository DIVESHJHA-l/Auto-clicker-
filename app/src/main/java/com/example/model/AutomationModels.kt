package com.example.model

import java.util.UUID

enum class AutomationMode(val label: String, val shortLabel: String) {
    SINGLE_TARGET("Single Target", "Single"),
    MULTI_TARGET("Multi Target", "Multi"),
    AUTO_SWIPE("Auto Swipe", "Swipe"),
    GESTURE_REPLAY("Gesture Replay", "Gesture")
}

enum class EngineStatus {
    IDLE,
    COUNTDOWN,
    RUNNING,
    PAUSED,
    STOPPING
}

enum class SessionOutcome(val label: String) {
    COMPLETED("Completed"),
    STOPPED("Stopped"),
    LIMIT_REACHED("Limit Reached"),
    TIMER_EXPIRED("Timer Expired"),
    INTERRUPTED("Interrupted")
}

enum class ThemeMode(val label: String) {
    DARK("Dark"),
    LIGHT("Light"),
    SYSTEM("System")
}

enum class FloatingPanelSize(val label: String, val scale: Float) {
    COMPACT("Compact", 0.86f),
    MEDIUM("Medium", 1.0f),
    LARGE("Large", 1.16f)
}

enum class PermissionState {
    ENABLED,
    DISABLED,
    ACTION_REQUIRED
}

data class PermissionStatus(
    val accessibility: PermissionState = PermissionState.ACTION_REQUIRED,
    val overlay: PermissionState = PermissionState.ACTION_REQUIRED,
    val notifications: PermissionState = PermissionState.DISABLED
) {
    val allRequiredGranted: Boolean
        get() = accessibility == PermissionState.ENABLED && overlay == PermissionState.ENABLED

    val canDispatchGestures: Boolean
        get() = accessibility == PermissionState.ENABLED
}

data class AdvancedTimingConfig(
    val countdownSeconds: Int = 0,
    val executionDelayMs: Long = 0L,
    val randomIntervalMs: Long = 0L,
    val randomPositionRadiusPx: Int = 0,
    val autoStopMinutes: Int = 0,
    val autoStopSeconds: Int = 0
) {
    val autoStopTotalMs: Long
        get() = (autoStopMinutes.coerceAtLeast(0) * 60L + autoStopSeconds.coerceAtLeast(0)) * 1000L
}

data class SingleTargetConfig(
    val x: Float = 540f,
    val y: Float = 960f,
    val intervalMs: Long = 300L,
    val clickDurationMs: Long = 50L,
    val unlimited: Boolean = true,
    val clickLimit: Int = 100,
    val timing: AdvancedTimingConfig = AdvancedTimingConfig()
)

data class ClickTarget(
    val id: String = UUID.randomUUID().toString(),
    val label: String = "Target",
    val x: Float = 540f,
    val y: Float = 860f,
    val intervalMs: Long = 400L,
    val clickDurationMs: Long = 50L,
    val enabled: Boolean = true
)

data class MultiTargetProfile(
    val id: String = UUID.randomUUID().toString(),
    val name: String = "Default Sequence",
    val targets: List<ClickTarget> = listOf(
        ClickTarget(label = "Target 1", x = 360f, y = 760f, intervalMs = 450L, clickDurationMs = 50L),
        ClickTarget(label = "Target 2", x = 720f, y = 1020f, intervalMs = 450L, clickDurationMs = 50L)
    ),
    val repeatForever: Boolean = true,
    val repeatCount: Int = 10,
    val timing: AdvancedTimingConfig = AdvancedTimingConfig(),
    val updatedAtMs: Long = System.currentTimeMillis()
)

data class SwipePath(
    val id: String = UUID.randomUUID().toString(),
    val label: String = "Swipe",
    val startX: Float = 540f,
    val startY: Float = 1480f,
    val endX: Float = 540f,
    val endY: Float = 580f,
    val durationMs: Long = 380L,
    val delayAfterMs: Long = 900L,
    val enabled: Boolean = true
)

data class SwipePreset(
    val id: String = UUID.randomUUID().toString(),
    val name: String = "Vertical Scroll",
    val paths: List<SwipePath> = listOf(
        SwipePath(label = "Swipe 1", startX = 540f, startY = 1460f, endX = 540f, endY = 620f)
    ),
    val repeatForever: Boolean = true,
    val repeatCount: Int = 20,
    val timing: AdvancedTimingConfig = AdvancedTimingConfig(),
    val updatedAtMs: Long = System.currentTimeMillis()
)

data class GesturePoint(
    val x: Float,
    val y: Float,
    val offsetMs: Long = 0L
)

data class GestureStroke(
    val points: List<GesturePoint>,
    val startDelayMs: Long,
    val durationMs: Long
) {
    val isTap: Boolean
        get() = points.size <= 2 && run {
            val first = points.firstOrNull() ?: return@run true
            val last = points.lastOrNull() ?: return@run true
            val dx = last.x - first.x
            val dy = last.y - first.y
            (dx * dx + dy * dy) < 256f
        }
}

data class RecordedGesture(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val strokes: List<GestureStroke>,
    val sourceWidth: Int = 1080,
    val sourceHeight: Int = 2400,
    val repeatForever: Boolean = false,
    val repeatCount: Int = 1,
    val loopDelayMs: Long = 500L,
    val speedMultiplier: Float = 1.0f,
    val createdAtMs: Long = System.currentTimeMillis()
) {
    val totalDurationMs: Long
        get() = strokes.maxOfOrNull { it.startDelayMs + it.durationMs } ?: 0L
}

data class SessionRecord(
    val id: String = UUID.randomUUID().toString(),
    val mode: AutomationMode,
    val profileName: String,
    val actionCount: Int,
    val interruptedCount: Int = 0,
    val durationMs: Long,
    val startedAtMs: Long,
    val outcome: SessionOutcome
)

data class AppSettings(
    val themeMode: ThemeMode = ThemeMode.DARK,
    val hapticFeedback: Boolean = true,
    val soundFeedback: Boolean = false,
    val panelOpacity: Float = 0.94f,
    val panelSize: FloatingPanelSize = FloatingPanelSize.MEDIUM,
    val defaultClickIntervalMs: Long = 300L,
    val defaultClickDurationMs: Long = 50L,
    val defaultSwipeDurationMs: Long = 380L,
    val keepScreenOn: Boolean = false,
    val onboardingCompleted: Boolean = false
)

data class EngineState(
    val status: EngineStatus = EngineStatus.IDLE,
    val activeMode: AutomationMode = AutomationMode.SINGLE_TARGET,
    val activeProfileName: String = "",
    val completedActions: Int = 0,
    val interruptedActions: Int = 0,
    val completedCycles: Int = 0,
    val currentTargetIndex: Int = -1,
    val countdownRemainingSec: Int = 0,
    val elapsedMs: Long = 0L,
    val remainingAutoStopMs: Long? = null,
    val lastPulseTargetId: String? = null,
    val lastPulseTimestampMs: Long = 0L,
    val lastError: String? = null
) {
    val isActive: Boolean
        get() = status == EngineStatus.RUNNING || status == EngineStatus.PAUSED || status == EngineStatus.COUNTDOWN
}

data class ClickDataSnapshot(
    val singleConfig: SingleTargetConfig = SingleTargetConfig(),
    val multiProfiles: List<MultiTargetProfile> = listOf(MultiTargetProfile()),
    val activeMultiProfileId: String = multiProfiles.first().id
) {
    val activeMultiProfile: MultiTargetProfile
        get() = multiProfiles.firstOrNull { it.id == activeMultiProfileId }
            ?: multiProfiles.first()
}

data class SwipeDataSnapshot(
    val presets: List<SwipePreset> = listOf(SwipePreset()),
    val activePresetId: String = presets.first().id
) {
    val activePreset: SwipePreset
        get() = presets.firstOrNull { it.id == activePresetId }
            ?: presets.first()
}

data class AppBackup(
    val schemaVersion: Int = 1,
    val exportedAtMs: Long = System.currentTimeMillis(),
    val settings: AppSettings,
    val singleConfig: SingleTargetConfig,
    val multiProfiles: List<MultiTargetProfile>,
    val swipePresets: List<SwipePreset>,
    val recordedGestures: List<RecordedGesture>
)
