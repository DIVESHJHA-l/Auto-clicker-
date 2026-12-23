package com.example.data

import com.example.model.GesturePoint
import com.example.model.GestureStroke
import com.example.model.RecordedGesture
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File
import java.util.UUID
import kotlin.math.hypot

/**
 * Manages persisted recorded touch gestures and provides a real-time stroke capture session
 * used by both the in-app practice pad and the full-screen translucent capture overlay.
 */
class GestureRecorder(
    storageDir: File,
    private val scope: CoroutineScope
) {
    private val store = AtomicFileStore(File(storageDir, "gestures.json"))
    private val _recordings = MutableStateFlow(loadInitial())
    val recordings: StateFlow<List<RecordedGesture>> = _recordings.asStateFlow()

    private val _selectedGestureId = MutableStateFlow<String?>(_recordings.value.firstOrNull()?.id)
    val selectedGestureId: StateFlow<String?> = _selectedGestureId.asStateFlow()

    private fun loadInitial(): List<RecordedGesture> {
        val raw = store.readTextOrNull() ?: return emptyList()
        return runCatching { JsonCodec.decodeGestures(raw) }.getOrDefault(emptyList())
    }

    private fun mutate(transform: (List<RecordedGesture>) -> List<RecordedGesture>) {
        var next: List<RecordedGesture>? = null
        _recordings.update { current ->
            transform(current).also { next = it }
        }
        next?.let { list ->
            scope.launch(Dispatchers.IO) {
                store.writeText(JsonCodec.encodeGestures(list))
            }
        }
    }

    fun selectGesture(id: String?) {
        _selectedGestureId.value = id
    }

    fun getGesture(id: String?): RecordedGesture? {
        if (id == null) return _recordings.value.firstOrNull()
        return _recordings.value.firstOrNull { it.id == id }
    }

    fun saveRecording(
        name: String,
        strokes: List<GestureStroke>,
        sourceWidth: Int,
        sourceHeight: Int
    ): RecordedGesture? {
        val valid = strokes.filter { it.points.isNotEmpty() }
        if (valid.isEmpty()) return null
        val normalizedStart = valid.minOf { it.startDelayMs }
        val normalized = valid.map { stroke ->
            stroke.copy(
                startDelayMs = (stroke.startDelayMs - normalizedStart).coerceAtLeast(0L),
                durationMs = stroke.durationMs.coerceIn(25L, 60_000L)
            )
        }
        val trimmed = name.trim().ifBlank { "Gesture ${_recordings.value.size + 1}" }
        val gesture = RecordedGesture(
            id = UUID.randomUUID().toString(),
            name = trimmed,
            strokes = normalized,
            sourceWidth = sourceWidth.coerceAtLeast(100),
            sourceHeight = sourceHeight.coerceAtLeast(100),
            createdAtMs = System.currentTimeMillis()
        )
        mutate { listOf(gesture) + it }
        _selectedGestureId.value = gesture.id
        return gesture
    }

    fun renameRecording(id: String, newName: String) {
        val trimmed = newName.trim()
        if (trimmed.isBlank()) return
        mutate { list -> list.map { if (it.id == id) it.copy(name = trimmed) else it } }
    }

    fun updatePlaybackSettings(
        id: String,
        repeatForever: Boolean,
        repeatCount: Int,
        speedMultiplier: Float,
        loopDelayMs: Long
    ) {
        mutate { list ->
            list.map {
                if (it.id == id) {
                    it.copy(
                        repeatForever = repeatForever,
                        repeatCount = repeatCount.coerceIn(1, 10_000),
                        speedMultiplier = speedMultiplier.coerceIn(0.25f, 4.0f),
                        loopDelayMs = loopDelayMs.coerceIn(50L, 600_000L)
                    )
                } else it
            }
        }
    }

    fun deleteRecording(id: String) {
        mutate { list -> list.filterNot { it.id == id } }
        if (_selectedGestureId.value == id) {
            _selectedGestureId.value = _recordings.value.firstOrNull()?.id
        }
    }

    fun importRecordings(gestures: List<RecordedGesture>) {
        if (gestures.isEmpty()) return
        mutate { gestures }
        _selectedGestureId.value = gestures.firstOrNull()?.id
    }

    /**
     * Stateful builder for capturing a sequence of real pointer strokes.
     */
    class CaptureSession {
        private var sessionStartMs: Long = 0L
        private var currentStrokeStartMs: Long = 0L
        private val currentPoints = mutableListOf<GesturePoint>()
        private val completedStrokes = mutableListOf<GestureStroke>()

        val strokes: List<GestureStroke> get() = completedStrokes.toList()
        val activePoints: List<GesturePoint> get() = currentPoints.toList()

        fun onDown(x: Float, y: Float, eventTimeMs: Long) {
            if (sessionStartMs == 0L) sessionStartMs = eventTimeMs
            currentStrokeStartMs = eventTimeMs
            currentPoints.clear()
            currentPoints.add(GesturePoint(x, y, 0L))
        }

        fun onMove(x: Float, y: Float, eventTimeMs: Long) {
            val last = currentPoints.lastOrNull() ?: return
            val dist = hypot((x - last.x).toDouble(), (y - last.y).toDouble())
            if (dist >= MIN_SAMPLE_DISTANCE_PX && currentPoints.size < MAX_POINTS_PER_STROKE) {
                val offset = (eventTimeMs - currentStrokeStartMs).coerceAtLeast(0L)
                currentPoints.add(GesturePoint(x, y, offset))
            }
        }

        fun onUp(x: Float, y: Float, eventTimeMs: Long): GestureStroke? {
            if (currentPoints.isEmpty()) return null
            val offset = (eventTimeMs - currentStrokeStartMs).coerceAtLeast(0L)
            val last = currentPoints.last()
            if (hypot((x - last.x).toDouble(), (y - last.y).toDouble()) >= 2.0) {
                currentPoints.add(GesturePoint(x, y, offset))
            }
            val startDelay = (currentStrokeStartMs - sessionStartMs).coerceAtLeast(0L)
            val duration = (eventTimeMs - currentStrokeStartMs).coerceIn(30L, 60_000L)
            val stroke = GestureStroke(
                points = currentPoints.toList(),
                startDelayMs = startDelay,
                durationMs = duration
            )
            completedStrokes.add(stroke)
            currentPoints.clear()
            return stroke
        }

        fun undoLast(): Boolean {
            if (completedStrokes.isEmpty()) return false
            completedStrokes.removeAt(completedStrokes.lastIndex)
            if (completedStrokes.isEmpty()) sessionStartMs = 0L
            return true
        }

        fun clear() {
            sessionStartMs = 0L
            currentStrokeStartMs = 0L
            currentPoints.clear()
            completedStrokes.clear()
        }

        companion object {
            private const val MIN_SAMPLE_DISTANCE_PX = 8.0
            private const val MAX_POINTS_PER_STROKE = 180
        }
    }
}
