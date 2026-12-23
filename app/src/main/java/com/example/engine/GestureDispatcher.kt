package com.example.engine

import com.example.model.GesturePoint

data class ScreenBounds(
    val width: Int,
    val height: Int
)

enum class DispatchResult {
    COMPLETED,
    CANCELLED,
    UNAVAILABLE
}

/**
 * Abstraction over Android AccessibilityService.dispatchGesture so the automation engine
 * remains completely decoupled and deterministically testable on the JVM.
 */
interface GestureDispatcher {
    fun isConnected(): Boolean
    fun getScreenBounds(): ScreenBounds
    suspend fun dispatchClick(x: Float, y: Float, durationMs: Long): DispatchResult
    suspend fun dispatchSwipe(
        startX: Float,
        startY: Float,
        endX: Float,
        endY: Float,
        durationMs: Long
    ): DispatchResult

    suspend fun dispatchPath(
        points: List<GesturePoint>,
        durationMs: Long
    ): DispatchResult
}

interface FeedbackPlayer {
    fun onActionDispatched()
    fun onSessionStarted()
    fun onSessionStopped()
}

object NoOpFeedbackPlayer : FeedbackPlayer {
    override fun onActionDispatched() = Unit
    override fun onSessionStarted() = Unit
    override fun onSessionStopped() = Unit
}
