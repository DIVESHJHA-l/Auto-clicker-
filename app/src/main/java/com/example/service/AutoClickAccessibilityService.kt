package com.example.service

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.content.Intent
import android.graphics.Path
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.util.DisplayMetrics
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import com.example.engine.DispatchResult
import com.example.engine.ScreenBounds
import com.example.model.GesturePoint
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume

/**
 * Native Android AccessibilityService dedicated strictly to dispatching user-requested
 * taps, swipes, and recorded gesture paths via AccessibilityService.dispatchGesture().
 * Window content retrieval is disabled in accessibility_service_config.xml.
 */
class AutoClickAccessibilityService : AccessibilityService() {

    private val mainHandler = Handler(Looper.getMainLooper())

    override fun onServiceConnected() {
        super.onServiceConnected()
        ServiceBridge.attachAccessibilityService(this)
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        // Intentionally unused: this app never reads screen text, passwords, or UI content.
    }

    override fun onInterrupt() {
        // Individual gesture cancellations are handled via GestureResultCallback.
    }

    override fun onUnbind(intent: Intent?): Boolean {
        ServiceBridge.detachAccessibilityService(this)
        return super.onUnbind(intent)
    }

    override fun onDestroy() {
        ServiceBridge.detachAccessibilityService(this)
        super.onDestroy()
    }

    fun readDisplayBounds(): ScreenBounds {
        val wm = getSystemService(WINDOW_SERVICE) as? WindowManager
            ?: return ScreenBounds(1080, 2400)
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val rect = wm.maximumWindowMetrics.bounds
            ScreenBounds(rect.width().coerceAtLeast(1), rect.height().coerceAtLeast(1))
        } else {
            val metrics = DisplayMetrics()
            @Suppress("DEPRECATION")
            wm.defaultDisplay.getRealMetrics(metrics)
            ScreenBounds(metrics.widthPixels.coerceAtLeast(1), metrics.heightPixels.coerceAtLeast(1))
        }
    }

    suspend fun performClickGesture(x: Float, y: Float, durationMs: Long): DispatchResult {
        val bounds = readDisplayBounds()
        val cx = x.coerceIn(0f, (bounds.width - 1).toFloat())
        val cy = y.coerceIn(0f, (bounds.height - 1).toFloat())
        val path = Path().apply { moveTo(cx, cy) }
        val stroke = GestureDescription.StrokeDescription(
            path,
            0L,
            durationMs.coerceIn(10L, MAX_STROKE_DURATION_MS)
        )
        return dispatchSafe(stroke)
    }

    suspend fun performSwipeGesture(
        startX: Float,
        startY: Float,
        endX: Float,
        endY: Float,
        durationMs: Long
    ): DispatchResult {
        val bounds = readDisplayBounds()
        val maxX = (bounds.width - 1).toFloat()
        val maxY = (bounds.height - 1).toFloat()
        val path = Path().apply {
            moveTo(startX.coerceIn(0f, maxX), startY.coerceIn(0f, maxY))
            lineTo(endX.coerceIn(0f, maxX), endY.coerceIn(0f, maxY))
        }
        val stroke = GestureDescription.StrokeDescription(
            path,
            0L,
            durationMs.coerceIn(25L, MAX_STROKE_DURATION_MS)
        )
        return dispatchSafe(stroke)
    }

    suspend fun performPathGesture(
        points: List<GesturePoint>,
        durationMs: Long
    ): DispatchResult {
        if (points.isEmpty()) return DispatchResult.CANCELLED
        val bounds = readDisplayBounds()
        val maxX = (bounds.width - 1).toFloat()
        val maxY = (bounds.height - 1).toFloat()
        val path = Path().apply {
            val first = points.first()
            moveTo(first.x.coerceIn(0f, maxX), first.y.coerceIn(0f, maxY))
            for (i in 1 until points.size) {
                val pt = points[i]
                lineTo(pt.x.coerceIn(0f, maxX), pt.y.coerceIn(0f, maxY))
            }
        }
        val stroke = GestureDescription.StrokeDescription(
            path,
            0L,
            durationMs.coerceIn(20L, MAX_STROKE_DURATION_MS)
        )
        return dispatchSafe(stroke)
    }

    private suspend fun dispatchSafe(
        stroke: GestureDescription.StrokeDescription
    ): DispatchResult = suspendCancellableCoroutine { cont ->
        val description = try {
            GestureDescription.Builder().addStroke(stroke).build()
        } catch (_: Throwable) {
            if (cont.isActive) cont.resume(DispatchResult.CANCELLED)
            return@suspendCancellableCoroutine
        }

        val callback = object : GestureResultCallback() {
            override fun onCompleted(gestureDescription: GestureDescription?) {
                if (cont.isActive) cont.resume(DispatchResult.COMPLETED)
            }

            override fun onCancelled(gestureDescription: GestureDescription?) {
                if (cont.isActive) cont.resume(DispatchResult.CANCELLED)
            }
        }

        val dispatched = try {
            dispatchGesture(description, callback, mainHandler)
        } catch (_: Throwable) {
            false
        }
        if (!dispatched && cont.isActive) {
            cont.resume(DispatchResult.CANCELLED)
        }
    }

    companion object {
        private const val MAX_STROKE_DURATION_MS = 59_000L
    }
}
