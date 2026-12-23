package com.example.data

import com.example.model.AutomationMode
import com.example.model.SessionRecord
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File

data class HistoryStats(
    val totalActions: Long = 0L,
    val totalSessions: Int = 0,
    val totalDurationMs: Long = 0L,
    val actionsByMode: Map<AutomationMode, Long> = emptyMap()
) {
    val averageDurationMs: Long
        get() = if (totalSessions > 0) totalDurationMs / totalSessions else 0L
}

class HistoryManager(
    storageDir: File,
    private val scope: CoroutineScope
) {
    private val store = AtomicFileStore(File(storageDir, "history_data.json"))
    private val _records = MutableStateFlow(loadInitial())
    val records: StateFlow<List<SessionRecord>> = _records.asStateFlow()

    private fun loadInitial(): List<SessionRecord> {
        val raw = store.readTextOrNull() ?: return emptyList()
        return runCatching { JsonCodec.decodeHistory(raw) }.getOrDefault(emptyList())
    }

    private fun mutate(transform: (List<SessionRecord>) -> List<SessionRecord>) {
        var next: List<SessionRecord>? = null
        _records.update { current ->
            transform(current).take(MAX_HISTORY_RECORDS).also { next = it }
        }
        next?.let { list ->
            scope.launch(Dispatchers.IO) {
                store.writeText(JsonCodec.encodeHistory(list))
            }
        }
    }

    fun recordSession(session: SessionRecord) {
        mutate { list -> listOf(session) + list }
    }

    fun deleteRecord(id: String) {
        mutate { list -> list.filterNot { it.id == id } }
    }

    fun clearAll() {
        mutate { emptyList() }
    }

    fun computeStats(records: List<SessionRecord> = _records.value): HistoryStats {
        var totalActions = 0L
        var totalDuration = 0L
        val byMode = mutableMapOf<AutomationMode, Long>()
        records.forEach { r ->
            totalActions += r.actionCount
            totalDuration += r.durationMs
            byMode[r.mode] = (byMode[r.mode] ?: 0L) + r.actionCount
        }
        return HistoryStats(
            totalActions = totalActions,
            totalSessions = records.size,
            totalDurationMs = totalDuration,
            actionsByMode = byMode
        )
    }

    companion object {
        private const val MAX_HISTORY_RECORDS = 500
    }
}
