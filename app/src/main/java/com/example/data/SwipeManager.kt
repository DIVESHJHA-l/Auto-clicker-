package com.example.data

import com.example.model.SwipeDataSnapshot
import com.example.model.SwipePath
import com.example.model.SwipePreset
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File
import java.util.UUID

class SwipeManager(
    storageDir: File,
    private val scope: CoroutineScope,
    initialWidth: Int = 1080,
    initialHeight: Int = 2400
) {
    private val store = AtomicFileStore(File(storageDir, "swipe_data.json"))
    private val _state = MutableStateFlow(loadInitial(initialWidth, initialHeight))
    val state: StateFlow<SwipeDataSnapshot> = _state.asStateFlow()

    private fun loadInitial(width: Int, height: Int): SwipeDataSnapshot {
        val raw = store.readTextOrNull()
        if (!raw.isNullOrBlank()) {
            runCatching { return JsonCodec.decodeSwipeData(raw) }
        }
        val scrollDown = SwipePreset(
            name = "Scroll Down",
            paths = listOf(
                SwipePath(
                    label = "Swipe Up to Scroll",
                    startX = width * 0.5f,
                    startY = height * 0.72f,
                    endX = width * 0.5f,
                    endY = height * 0.28f,
                    durationMs = 380L,
                    delayAfterMs = 1200L
                )
            )
        )
        return SwipeDataSnapshot(
            presets = listOf(scrollDown),
            activePresetId = scrollDown.id
        )
    }

    private fun mutate(transform: (SwipeDataSnapshot) -> SwipeDataSnapshot) {
        var next: SwipeDataSnapshot? = null
        _state.update { current ->
            transform(current).also { next = it }
        }
        next?.let { snap ->
            scope.launch(Dispatchers.IO) {
                store.writeText(JsonCodec.encodeSwipeData(snap))
            }
        }
    }

    fun selectPreset(presetId: String) {
        mutate { snap ->
            if (snap.presets.any { it.id == presetId }) snap.copy(activePresetId = presetId) else snap
        }
    }

    fun createPreset(name: String, width: Int, height: Int, defaultDurationMs: Long = 380L) {
        val trimmed = name.trim().ifBlank { "Swipe Preset ${_state.value.presets.size + 1}" }
        val preset = SwipePreset(
            id = UUID.randomUUID().toString(),
            name = trimmed,
            paths = listOf(
                SwipePath(
                    label = "Swipe 1",
                    startX = width * 0.5f,
                    startY = height * 0.7f,
                    endX = width * 0.5f,
                    endY = height * 0.3f,
                    durationMs = defaultDurationMs,
                    delayAfterMs = 1000L
                )
            )
        )
        mutate { snap -> snap.copy(presets = snap.presets + preset, activePresetId = preset.id) }
    }

    fun createDirectionalTemplate(direction: SwipeDirection, width: Int, height: Int, durationMs: Long) {
        val (name, sx, sy, ex, ey) = when (direction) {
            SwipeDirection.SCROLL_DOWN -> Quint("Scroll Down", 0.5f, 0.74f, 0.5f, 0.26f)
            SwipeDirection.SCROLL_UP -> Quint("Scroll Up", 0.5f, 0.28f, 0.5f, 0.74f)
            SwipeDirection.SWIPE_LEFT -> Quint("Swipe Left", 0.82f, 0.5f, 0.18f, 0.5f)
            SwipeDirection.SWIPE_RIGHT -> Quint("Swipe Right", 0.18f, 0.5f, 0.82f, 0.5f)
        }
        val path = SwipePath(
            label = name,
            startX = width * sx,
            startY = height * sy,
            endX = width * ex,
            endY = height * ey,
            durationMs = durationMs,
            delayAfterMs = 1000L
        )
        updateActivePreset { preset ->
            preset.copy(paths = preset.paths + path)
        }
    }

    fun renamePreset(presetId: String, newName: String) {
        val trimmed = newName.trim()
        if (trimmed.isBlank()) return
        mutate { snap ->
            snap.copy(
                presets = snap.presets.map { p ->
                    if (p.id == presetId) p.copy(name = trimmed, updatedAtMs = System.currentTimeMillis()) else p
                }
            )
        }
    }

    fun deletePreset(presetId: String) {
        mutate { snap ->
            val remaining = snap.presets.filterNot { it.id == presetId }
            val safe = remaining.ifEmpty { listOf(SwipePreset(name = "Scroll Down")) }
            val active = if (snap.activePresetId == presetId) safe.first().id else snap.activePresetId
            snap.copy(presets = safe, activePresetId = active)
        }
    }

    fun updateActivePreset(transform: (SwipePreset) -> SwipePreset) {
        val activeId = _state.value.activePresetId
        mutate { snap ->
            snap.copy(
                presets = snap.presets.map { p ->
                    if (p.id == activeId) transform(p).copy(updatedAtMs = System.currentTimeMillis()) else p
                }
            )
        }
    }

    fun addPathToActivePreset(width: Int, height: Int, defaultDurationMs: Long = 380L): SwipePath {
        val count = _state.value.activePreset.paths.size
        val offset = ((count % 4) * 0.06f) - 0.09f
        val path = SwipePath(
            label = "Swipe ${count + 1}",
            startX = (width * (0.5f + offset)).coerceIn(80f, (width - 80).coerceAtLeast(80).toFloat()),
            startY = height * 0.68f,
            endX = (width * (0.5f + offset)).coerceIn(80f, (width - 80).coerceAtLeast(80).toFloat()),
            endY = height * 0.32f,
            durationMs = defaultDurationMs,
            delayAfterMs = 1000L
        )
        updateActivePreset { it.copy(paths = it.paths + path) }
        return path
    }

    fun updatePath(pathId: String, transform: (SwipePath) -> SwipePath) {
        updateActivePreset { preset ->
            preset.copy(paths = preset.paths.map { if (it.id == pathId) transform(it) else it })
        }
    }

    fun removePath(pathId: String) {
        updateActivePreset { preset ->
            preset.copy(paths = preset.paths.filterNot { it.id == pathId })
        }
    }

    fun movePath(pathId: String, delta: Int) {
        updateActivePreset { preset ->
            val idx = preset.paths.indexOfFirst { it.id == pathId }
            if (idx == -1) return@updateActivePreset preset
            val next = (idx + delta).coerceIn(0, preset.paths.lastIndex)
            if (idx == next) return@updateActivePreset preset
            val mutable = preset.paths.toMutableList()
            val item = mutable.removeAt(idx)
            mutable.add(next, item)
            preset.copy(paths = mutable)
        }
    }

    fun importPresets(presets: List<SwipePreset>) {
        if (presets.isEmpty()) return
        mutate {
            SwipeDataSnapshot(presets = presets, activePresetId = presets.first().id)
        }
    }

    private data class Quint(val name: String, val sx: Float, val sy: Float, val ex: Float, val ey: Float)
}

enum class SwipeDirection(val label: String) {
    SCROLL_DOWN("Scroll Down"),
    SCROLL_UP("Scroll Up"),
    SWIPE_LEFT("Swipe Left"),
    SWIPE_RIGHT("Swipe Right")
}
