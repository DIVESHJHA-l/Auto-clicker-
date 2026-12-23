package com.example.service

import com.example.engine.DispatchResult
import com.example.engine.GestureDispatcher
import com.example.engine.ScreenBounds
import com.example.model.AutomationMode
import com.example.model.GesturePoint
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Process-local bridge connecting AutoClickAccessibilityService, FloatingControlService,
 * AutomationEngine, and Compose UI without leaking Activity or Service references.
 */
object ServiceBridge : GestureDispatcher {

    @Volatile
    private var accessibilityService: AutoClickAccessibilityService? = null

    @Volatile
    private var onDisconnectCallback: (() -> Unit)? = null

    private val _accessibilityConnected = MutableStateFlow(false)
    val accessibilityConnected: StateFlow<Boolean> = _accessibilityConnected.asStateFlow()

    private val _overlayVisible = MutableStateFlow(false)
    val overlayVisible: StateFlow<Boolean> = _overlayVisible.asStateFlow()

    private val _overlayMode = MutableStateFlow(AutomationMode.SINGLE_TARGET)
    val overlayMode: StateFlow<AutomationMode> = _overlayMode.asStateFlow()

    private val _targetsHidden = MutableStateFlow(false)
    val targetsHidden: StateFlow<Boolean> = _targetsHidden.asStateFlow()

    fun setOnDisconnectCallback(callback: () -> Unit) {
        onDisconnectCallback = callback
    }

    fun attachAccessibilityService(service: AutoClickAccessibilityService) {
        accessibilityService = service
        _accessibilityConnected.value = true
    }

    fun detachAccessibilityService(service: AutoClickAccessibilityService) {
        if (accessibilityService === service) {
            accessibilityService = null
            _accessibilityConnected.value = false
            onDisconnectCallback?.invoke()
        }
    }

    fun setOverlayVisible(visible: Boolean) {
        _overlayVisible.value = visible
    }

    fun setOverlayMode(mode: AutomationMode) {
        _overlayMode.value = mode
    }

    fun setTargetsHidden(hidden: Boolean) {
        _targetsHidden.value = hidden
    }

    override fun isConnected(): Boolean = accessibilityService != null

    override fun getScreenBounds(): ScreenBounds {
        val svc = accessibilityService ?: return ScreenBounds(1080, 2400)
        return svc.readDisplayBounds()
    }

    override suspend fun dispatchClick(x: Float, y: Float, durationMs: Long): DispatchResult {
        val svc = accessibilityService ?: return DispatchResult.UNAVAILABLE
        return svc.performClickGesture(x, y, durationMs)
    }

    override suspend fun dispatchSwipe(
        startX: Float,
        startY: Float,
        endX: Float,
        endY: Float,
        durationMs: Long
    ): DispatchResult {
        val svc = accessibilityService ?: return DispatchResult.UNAVAILABLE
        return svc.performSwipeGesture(startX, startY, endX, endY, durationMs)
    }

    override suspend fun dispatchPath(
        points: List<GesturePoint>,
        durationMs: Long
    ): DispatchResult {
        val svc = accessibilityService ?: return DispatchResult.UNAVAILABLE
        return svc.performPathGesture(points, durationMs)
    }
}
