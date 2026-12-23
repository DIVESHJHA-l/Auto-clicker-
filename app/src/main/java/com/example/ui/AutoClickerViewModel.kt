package com.example.ui

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.AppContainer
import com.example.data.HistoryStats
import com.example.data.SwipeDirection
import com.example.model.AppSettings
import com.example.model.AutomationMode
import com.example.model.ClickDataSnapshot
import com.example.model.ClickTarget
import com.example.model.EngineState
import com.example.model.GestureStroke
import com.example.model.MultiTargetProfile
import com.example.model.PermissionStatus
import com.example.model.RecordedGesture
import com.example.model.SessionRecord
import com.example.model.SingleTargetConfig
import com.example.model.SwipeDataSnapshot
import com.example.model.SwipePath
import com.example.model.SwipePreset
import com.example.service.FloatingControlService
import com.example.service.PermissionHelper
import com.example.service.ServiceBridge
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class MainUiState(
    val settings: AppSettings = AppSettings(),
    val clickData: ClickDataSnapshot = ClickDataSnapshot(),
    val swipeData: SwipeDataSnapshot = SwipeDataSnapshot(),
    val recordings: List<RecordedGesture> = emptyList(),
    val selectedGestureId: String? = null,
    val history: List<SessionRecord> = emptyList(),
    val stats: HistoryStats = HistoryStats(),
    val engine: EngineState = EngineState(),
    val permissions: PermissionStatus = PermissionStatus(),
    val overlayVisible: Boolean = false,
    val activeOverlayMode: AutomationMode = AutomationMode.SINGLE_TARGET,
    val settingsLoaded: Boolean = false
)

sealed interface UiEvent {
    data class ShowMessage(val text: String) : UiEvent
    data object OpenPermissionWizard : UiEvent
}

class AutoClickerViewModel(
    private val container: AppContainer
) : ViewModel() {

    private val _permissions = MutableStateFlow(PermissionHelper.getStatus(container.appContext))
    private val _settingsLoaded = MutableStateFlow(false)
    private val _events = MutableSharedFlow<UiEvent>(extraBufferCapacity = 8)
    val events: SharedFlow<UiEvent> = _events.asSharedFlow()

    private val _showPermissionWizard = MutableStateFlow(false)
    val showPermissionWizard: StateFlow<Boolean> = _showPermissionWizard.asStateFlow()

    private val _targetTabMode = MutableStateFlow(AutomationMode.SINGLE_TARGET)
    val targetTabMode: StateFlow<AutomationMode> = _targetTabMode.asStateFlow()

    private val coreDataFlow = combine(
        container.settingsManager.settings,
        container.clickManager.state,
        container.swipeManager.state,
        container.gestureRecorder.recordings,
        container.historyManager.records
    ) { settings, clickData, swipeData, recordings, history ->
        CoreBundle(settings, clickData, swipeData, recordings, history)
    }

    private val runtimeFlow = combine(
        container.automationEngine.state,
        _permissions,
        ServiceBridge.overlayVisible,
        ServiceBridge.overlayMode,
        container.gestureRecorder.selectedGestureId
    ) { engine, perms, overlayVisible, overlayMode, selectedGesture ->
        RuntimeBundle(engine, perms, overlayVisible, overlayMode, selectedGesture)
    }

    val uiState: StateFlow<MainUiState> = combine(
        coreDataFlow,
        runtimeFlow,
        _settingsLoaded
    ) { core, runtime, loaded ->
        MainUiState(
            settings = core.settings,
            clickData = core.clickData,
            swipeData = core.swipeData,
            recordings = core.recordings,
            selectedGestureId = runtime.selectedGestureId,
            history = core.history,
            stats = container.historyManager.computeStats(core.history),
            engine = runtime.engine,
            permissions = runtime.permissions,
            overlayVisible = runtime.overlayVisible,
            activeOverlayMode = runtime.overlayMode,
            settingsLoaded = loaded
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = MainUiState()
    )

    init {
        viewModelScope.launch {
            container.settingsManager.settingsFlow.first()
            _settingsLoaded.value = true
        }
        viewModelScope.launch {
            ServiceBridge.accessibilityConnected.collect {
                refreshPermissions()
            }
        }
        viewModelScope.launch {
            container.automationEngine.state.collect { state ->
                val err = state.lastError
                if (err != null) {
                    emitMessage(err)
                    container.automationEngine.clearError()
                }
            }
        }
    }

    fun refreshPermissions() {
        _permissions.value = PermissionHelper.getStatus(container.appContext)
    }

    fun openPermissionWizard() {
        refreshPermissions()
        _showPermissionWizard.value = true
    }

    fun dismissPermissionWizard() {
        _showPermissionWizard.value = false
    }

    fun completeOnboarding() {
        viewModelScope.launch {
            container.settingsManager.setOnboardingCompleted()
            refreshPermissions()
            if (!_permissions.value.allRequiredGranted) {
                _showPermissionWizard.value = true
            }
        }
    }

    fun setTargetTabMode(mode: AutomationMode) {
        if (mode != AutomationMode.GESTURE_REPLAY) {
            _targetTabMode.value = mode
        }
    }

    fun launchOverlay(
        mode: AutomationMode,
        gestureId: String? = null,
        autoStart: Boolean = false
    ) {
        refreshPermissions()
        val perms = _permissions.value
        if (!perms.allRequiredGranted) {
            _showPermissionWizard.value = true
            emitMessage("Grant Accessibility and Overlay permissions first.")
            return
        }
        if (mode == AutomationMode.MULTI_TARGET &&
            container.clickManager.state.value.activeMultiProfile.targets.none { it.enabled }
        ) {
            emitMessage("Enable at least one click target first.")
            return
        }
        if (mode == AutomationMode.AUTO_SWIPE &&
            container.swipeManager.state.value.activePreset.paths.none { it.enabled }
        ) {
            emitMessage("Enable at least one swipe path first.")
            return
        }
        FloatingControlService.show(
            context = container.appContext,
            mode = mode,
            gestureId = gestureId,
            autoStart = autoStart
        )
        emitMessage("${mode.label} floating panel launched.")
    }

    fun closeOverlay() {
        container.automationEngine.stop()
        FloatingControlService.hide(container.appContext)
    }

    fun launchOverlayRecorder() {
        refreshPermissions()
        if (!_permissions.value.allRequiredGranted) {
            _showPermissionWizard.value = true
            emitMessage("Grant Accessibility and Overlay permissions to record over apps.")
            return
        }
        FloatingControlService.startRecording(container.appContext)
    }

    fun togglePauseResume() = container.automationEngine.togglePauseResume()

    fun stopEngine() = container.automationEngine.stop()

    // Single target actions
    fun updateSingleConfig(transform: (SingleTargetConfig) -> SingleTargetConfig) {
        container.clickManager.updateSingleConfig(transform)
    }

    fun resetSingleConfig() {
        val s = uiState.value.settings
        val b = container.currentDisplayBounds()
        container.clickManager.resetSingleConfig(s.defaultClickIntervalMs, s.defaultClickDurationMs, b.width, b.height)
        emitMessage("Single target configuration reset.")
    }

    // Multi target actions
    fun selectMultiProfile(id: String) = container.clickManager.selectMultiProfile(id)

    fun createMultiProfile(name: String) {
        val b = container.currentDisplayBounds()
        container.clickManager.createMultiProfile(name, b.width, b.height)
    }

    fun renameMultiProfile(id: String, name: String) = container.clickManager.renameMultiProfile(id, name)

    fun duplicateMultiProfile(id: String) = container.clickManager.duplicateMultiProfile(id)

    fun deleteMultiProfile(id: String) = container.clickManager.deleteMultiProfile(id)

    fun updateActiveMultiProfile(transform: (MultiTargetProfile) -> MultiTargetProfile) {
        container.clickManager.updateActiveMultiProfile(transform)
    }

    fun addTarget() {
        val b = container.currentDisplayBounds()
        val s = uiState.value.settings
        val count = uiState.value.clickData.activeMultiProfile.targets.size
        val dx = ((count % 3) - 1) * 110f
        val dy = ((count / 3 % 3) - 1) * 110f
        container.clickManager.addTargetToActiveProfile(
            x = (b.width * 0.5f + dx).coerceIn(100f, (b.width - 100).toFloat()),
            y = (b.height * 0.48f + dy).coerceIn(160f, (b.height - 160).toFloat()),
            defaultIntervalMs = s.defaultClickIntervalMs,
            defaultDurationMs = s.defaultClickDurationMs
        )
    }

    fun updateTarget(id: String, transform: (ClickTarget) -> ClickTarget) =
        container.clickManager.updateTarget(id, transform)

    fun removeTarget(id: String) = container.clickManager.removeTarget(id)

    fun moveTarget(id: String, delta: Int) = container.clickManager.moveTarget(id, delta)

    // Swipe actions
    fun selectSwipePreset(id: String) = container.swipeManager.selectPreset(id)

    fun createSwipePreset(name: String) {
        val b = container.currentDisplayBounds()
        container.swipeManager.createPreset(name, b.width, b.height, uiState.value.settings.defaultSwipeDurationMs)
    }

    fun addSwipeTemplate(direction: SwipeDirection) {
        val b = container.currentDisplayBounds()
        container.swipeManager.createDirectionalTemplate(
            direction,
            b.width,
            b.height,
            uiState.value.settings.defaultSwipeDurationMs
        )
        emitMessage("Added ${direction.label} path.")
    }

    fun renameSwipePreset(id: String, name: String) = container.swipeManager.renamePreset(id, name)

    fun deleteSwipePreset(id: String) = container.swipeManager.deletePreset(id)

    fun updateActiveSwipePreset(transform: (SwipePreset) -> SwipePreset) =
        container.swipeManager.updateActivePreset(transform)

    fun addSwipePath() {
        val b = container.currentDisplayBounds()
        container.swipeManager.addPathToActivePreset(b.width, b.height, uiState.value.settings.defaultSwipeDurationMs)
    }

    fun updateSwipePath(id: String, transform: (SwipePath) -> SwipePath) =
        container.swipeManager.updatePath(id, transform)

    fun removeSwipePath(id: String) = container.swipeManager.removePath(id)

    fun moveSwipePath(id: String, delta: Int) = container.swipeManager.movePath(id, delta)

    // Gesture recorder actions
    fun saveGesture(name: String, strokes: List<GestureStroke>, width: Int, height: Int) {
        val saved = container.gestureRecorder.saveRecording(name, strokes, width, height)
        if (saved != null) {
            emitMessage("Saved gesture \"${saved.name}\".")
        }
    }

    fun renameGesture(id: String, name: String) = container.gestureRecorder.renameRecording(id, name)

    fun deleteGesture(id: String) = container.gestureRecorder.deleteRecording(id)

    fun updateGesturePlayback(
        id: String,
        repeatForever: Boolean,
        repeatCount: Int,
        speedMultiplier: Float,
        loopDelayMs: Long
    ) {
        container.gestureRecorder.updatePlaybackSettings(id, repeatForever, repeatCount, speedMultiplier, loopDelayMs)
    }

    fun playGesture(gesture: RecordedGesture) {
        container.gestureRecorder.selectGesture(gesture.id)
        launchOverlay(AutomationMode.GESTURE_REPLAY, gestureId = gesture.id, autoStart = false)
    }

    // History actions
    fun deleteHistoryRecord(id: String) = container.historyManager.deleteRecord(id)

    fun clearHistory() {
        container.historyManager.clearAll()
        emitMessage("Session history cleared.")
    }

    // Settings & Backup
    fun updateSettings(transform: (AppSettings) -> AppSettings) {
        viewModelScope.launch { container.settingsManager.update(transform) }
    }

    fun resetSettings() {
        viewModelScope.launch {
            container.settingsManager.resetToDefaults(preserveOnboarding = true)
            emitMessage("Settings restored to defaults.")
        }
    }

    fun buildExportJson(): String = container.backupManager.buildExportJson()

    fun exportToUri(uri: Uri) {
        viewModelScope.launch {
            container.backupManager.exportToUri(uri)
                .onSuccess { emitMessage("Configuration exported successfully.") }
                .onFailure { emitMessage(it.message ?: "Export failed.") }
        }
    }

    fun importFromUri(uri: Uri) {
        viewModelScope.launch {
            container.backupManager.importFromUri(uri)
                .onSuccess { emitMessage("Imported ${it.multiProfiles.size} profiles and ${it.swipePresets.size} presets.") }
                .onFailure { emitMessage(it.message ?: "Import failed.") }
        }
    }

    fun importFromJson(raw: String) {
        viewModelScope.launch {
            container.backupManager.applyImportJson(raw)
                .onSuccess { emitMessage("Configuration imported successfully.") }
                .onFailure { emitMessage(it.message ?: "Invalid backup JSON.") }
        }
    }

    private fun emitMessage(msg: String) {
        _events.tryEmit(UiEvent.ShowMessage(msg))
    }

    private data class CoreBundle(
        val settings: AppSettings,
        val clickData: ClickDataSnapshot,
        val swipeData: SwipeDataSnapshot,
        val recordings: List<RecordedGesture>,
        val history: List<SessionRecord>
    )

    private data class RuntimeBundle(
        val engine: EngineState,
        val permissions: PermissionStatus,
        val overlayVisible: Boolean,
        val overlayMode: AutomationMode,
        val selectedGestureId: String?
    )

    class Factory(private val container: AppContainer) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            AutoClickerViewModel(container) as T
    }
}
