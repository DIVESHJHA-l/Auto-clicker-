package com.example.data

import com.example.model.ClickDataSnapshot
import com.example.model.ClickTarget
import com.example.model.MultiTargetProfile
import com.example.model.SingleTargetConfig
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File
import java.util.UUID

class ClickManager(
    storageDir: File,
    private val scope: CoroutineScope,
    initialWidth: Int = 1080,
    initialHeight: Int = 2400
) {
    private val store = AtomicFileStore(File(storageDir, "click_data.json"))
    private val _state = MutableStateFlow(loadInitial(initialWidth, initialHeight))
    val state: StateFlow<ClickDataSnapshot> = _state.asStateFlow()

    private fun loadInitial(width: Int, height: Int): ClickDataSnapshot {
        val raw = store.readTextOrNull()
        if (!raw.isNullOrBlank()) {
            runCatching { return JsonCodec.decodeClickData(raw) }
        }
        val cx = (width * 0.5f).coerceAtLeast(120f)
        val cy = (height * 0.48f).coerceAtLeast(200f)
        val defaultProfile = MultiTargetProfile(
            name = "Default Sequence",
            targets = listOf(
                ClickTarget(label = "Target 1", x = width * 0.34f, y = height * 0.38f, intervalMs = 450L, clickDurationMs = 50L),
                ClickTarget(label = "Target 2", x = width * 0.66f, y = height * 0.54f, intervalMs = 450L, clickDurationMs = 50L)
            )
        )
        return ClickDataSnapshot(
            singleConfig = SingleTargetConfig(x = cx, y = cy),
            multiProfiles = listOf(defaultProfile),
            activeMultiProfileId = defaultProfile.id
        )
    }

    private fun mutate(transform: (ClickDataSnapshot) -> ClickDataSnapshot) {
        var nextSnapshot: ClickDataSnapshot? = null
        _state.update { current ->
            transform(current).also { nextSnapshot = it }
        }
        nextSnapshot?.let { snapshot ->
            scope.launch(Dispatchers.IO) {
                store.writeText(JsonCodec.encodeClickData(snapshot))
            }
        }
    }

    fun updateSingleConfig(transform: (SingleTargetConfig) -> SingleTargetConfig) {
        mutate { it.copy(singleConfig = transform(it.singleConfig)) }
    }

    fun updateSinglePosition(x: Float, y: Float) {
        mutate { it.copy(singleConfig = it.singleConfig.copy(x = x, y = y)) }
    }

    fun resetSingleConfig(defaultIntervalMs: Long, defaultDurationMs: Long, width: Int, height: Int) {
        mutate {
            it.copy(
                singleConfig = SingleTargetConfig(
                    x = width * 0.5f,
                    y = height * 0.48f,
                    intervalMs = defaultIntervalMs,
                    clickDurationMs = defaultDurationMs
                )
            )
        }
    }

    fun selectMultiProfile(profileId: String) {
        mutate { snap ->
            if (snap.multiProfiles.any { it.id == profileId }) {
                snap.copy(activeMultiProfileId = profileId)
            } else snap
        }
    }

    fun createMultiProfile(name: String, width: Int = 1080, height: Int = 2400) {
        val trimmed = name.trim().ifBlank { "Sequence ${_state.value.multiProfiles.size + 1}" }
        val profile = MultiTargetProfile(
            id = UUID.randomUUID().toString(),
            name = trimmed,
            targets = listOf(
                ClickTarget(label = "Target 1", x = width * 0.5f, y = height * 0.45f)
            )
        )
        mutate { snap ->
            snap.copy(
                multiProfiles = snap.multiProfiles + profile,
                activeMultiProfileId = profile.id
            )
        }
    }

    fun renameMultiProfile(profileId: String, newName: String) {
        val trimmed = newName.trim()
        if (trimmed.isBlank()) return
        updateProfile(profileId) { it.copy(name = trimmed, updatedAtMs = System.currentTimeMillis()) }
    }

    fun duplicateMultiProfile(profileId: String) {
        mutate { snap ->
            val source = snap.multiProfiles.firstOrNull { it.id == profileId } ?: return@mutate snap
            val copy = source.copy(
                id = UUID.randomUUID().toString(),
                name = "${source.name} Copy",
                targets = source.targets.map { it.copy(id = UUID.randomUUID().toString()) },
                updatedAtMs = System.currentTimeMillis()
            )
            snap.copy(
                multiProfiles = snap.multiProfiles + copy,
                activeMultiProfileId = copy.id
            )
        }
    }

    fun deleteMultiProfile(profileId: String) {
        mutate { snap ->
            val remaining = snap.multiProfiles.filterNot { it.id == profileId }
            val safeList = remaining.ifEmpty { listOf(MultiTargetProfile(name = "Default Sequence")) }
            val nextActive = if (snap.activeMultiProfileId == profileId) {
                safeList.first().id
            } else snap.activeMultiProfileId
            snap.copy(multiProfiles = safeList, activeMultiProfileId = nextActive)
        }
    }

    fun updateActiveMultiProfile(transform: (MultiTargetProfile) -> MultiTargetProfile) {
        updateProfile(_state.value.activeMultiProfileId, transform)
    }

    private fun updateProfile(profileId: String, transform: (MultiTargetProfile) -> MultiTargetProfile) {
        mutate { snap ->
            val updated = snap.multiProfiles.map { profile ->
                if (profile.id == profileId) {
                    transform(profile).copy(updatedAtMs = System.currentTimeMillis())
                } else profile
            }
            snap.copy(multiProfiles = updated)
        }
    }

    fun addTargetToActiveProfile(
        x: Float,
        y: Float,
        defaultIntervalMs: Long = 400L,
        defaultDurationMs: Long = 50L
    ): ClickTarget {
        val currentCount = _state.value.activeMultiProfile.targets.size
        val target = ClickTarget(
            id = UUID.randomUUID().toString(),
            label = "Target ${currentCount + 1}",
            x = x,
            y = y,
            intervalMs = defaultIntervalMs,
            clickDurationMs = defaultDurationMs,
            enabled = true
        )
        updateActiveMultiProfile { it.copy(targets = it.targets + target) }
        return target
    }

    fun updateTarget(targetId: String, transform: (ClickTarget) -> ClickTarget) {
        updateActiveMultiProfile { profile ->
            profile.copy(
                targets = profile.targets.map { t -> if (t.id == targetId) transform(t) else t }
            )
        }
    }

    fun updateTargetPosition(targetId: String, x: Float, y: Float) {
        updateTarget(targetId) { it.copy(x = x, y = y) }
    }

    fun removeTarget(targetId: String) {
        updateActiveMultiProfile { profile ->
            profile.copy(targets = profile.targets.filterNot { it.id == targetId })
        }
    }

    fun moveTarget(targetId: String, delta: Int) {
        updateActiveMultiProfile { profile ->
            val idx = profile.targets.indexOfFirst { it.id == targetId }
            if (idx == -1) return@updateActiveMultiProfile profile
            val targetIdx = (idx + delta).coerceIn(0, profile.targets.lastIndex)
            if (idx == targetIdx) return@updateActiveMultiProfile profile
            val mutable = profile.targets.toMutableList()
            val item = mutable.removeAt(idx)
            mutable.add(targetIdx, item)
            profile.copy(targets = mutable)
        }
    }

    fun importData(single: SingleTargetConfig, profiles: List<MultiTargetProfile>) {
        mutate { snap ->
            val merged = profiles.ifEmpty { snap.multiProfiles }
            snap.copy(
                singleConfig = single,
                multiProfiles = merged,
                activeMultiProfileId = merged.first().id
            )
        }
    }
}
