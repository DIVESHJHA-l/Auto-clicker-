package com.example.data

import android.content.Context
import android.net.Uri
import com.example.model.AppBackup
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class BackupManager(
    private val context: Context,
    private val settingsManager: SettingsManager,
    private val clickManager: ClickManager,
    private val swipeManager: SwipeManager,
    private val gestureRecorder: GestureRecorder
) {
    fun buildExportJson(): String {
        val clickSnap = clickManager.state.value
        val backup = AppBackup(
            schemaVersion = 1,
            exportedAtMs = System.currentTimeMillis(),
            settings = settingsManager.settings.value,
            singleConfig = clickSnap.singleConfig,
            multiProfiles = clickSnap.multiProfiles,
            swipePresets = swipeManager.state.value.presets,
            recordedGestures = gestureRecorder.recordings.value
        )
        return JsonCodec.encodeBackup(backup)
    }

    suspend fun exportToUri(uri: Uri): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val json = buildExportJson()
            context.contentResolver.openOutputStream(uri)?.use { out ->
                out.write(json.toByteArray(Charsets.UTF_8))
                out.flush()
            } ?: error("Unable to open destination file for writing.")
        }
    }

    suspend fun importFromUri(uri: Uri): Result<AppBackup> = withContext(Dispatchers.IO) {
        runCatching {
            val raw = context.contentResolver.openInputStream(uri)?.use { input ->
                input.bufferedReader(Charsets.UTF_8).readText()
            } ?: error("Unable to read selected backup file.")
            applyImportJson(raw).getOrThrow()
        }
    }

    suspend fun applyImportJson(raw: String): Result<AppBackup> = withContext(Dispatchers.IO) {
        runCatching {
            val trimmed = raw.trim()
            require(trimmed.startsWith("{")) { "Backup data must be a valid JSON object." }
            val parsed = JsonCodec.decodeBackup(trimmed, settingsManager.settings.value)
            settingsManager.update { current ->
                parsed.settings.copy(onboardingCompleted = current.onboardingCompleted)
            }
            clickManager.importData(parsed.singleConfig, parsed.multiProfiles)
            if (parsed.swipePresets.isNotEmpty()) {
                swipeManager.importPresets(parsed.swipePresets)
            }
            if (parsed.recordedGestures.isNotEmpty()) {
                gestureRecorder.importRecordings(parsed.recordedGestures)
            }
            parsed
        }
    }
}
