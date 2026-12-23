package com.example.data

import com.example.model.AdvancedTimingConfig
import com.example.model.AppBackup
import com.example.model.AppSettings
import com.example.model.AutomationMode
import com.example.model.ClickDataSnapshot
import com.example.model.ClickTarget
import com.example.model.FloatingPanelSize
import com.example.model.GesturePoint
import com.example.model.GestureStroke
import com.example.model.MultiTargetProfile
import com.example.model.RecordedGesture
import com.example.model.SessionOutcome
import com.example.model.SessionRecord
import com.example.model.SingleTargetConfig
import com.example.model.SwipeDataSnapshot
import com.example.model.SwipePath
import com.example.model.SwipePreset
import com.example.model.ThemeMode
import org.json.JSONArray
import org.json.JSONObject

object JsonCodec {

    fun encodeTiming(t: AdvancedTimingConfig): JSONObject = JSONObject().apply {
        put("countdownSeconds", t.countdownSeconds)
        put("executionDelayMs", t.executionDelayMs)
        put("randomIntervalMs", t.randomIntervalMs)
        put("randomPositionRadiusPx", t.randomPositionRadiusPx)
        put("autoStopMinutes", t.autoStopMinutes)
        put("autoStopSeconds", t.autoStopSeconds)
    }

    fun decodeTiming(obj: JSONObject?): AdvancedTimingConfig {
        if (obj == null) return AdvancedTimingConfig()
        return AdvancedTimingConfig(
            countdownSeconds = obj.optInt("countdownSeconds", 0).coerceIn(0, 60),
            executionDelayMs = obj.optLong("executionDelayMs", 0L).coerceIn(0L, 60_000L),
            randomIntervalMs = obj.optLong("randomIntervalMs", 0L).coerceIn(0L, 10_000L),
            randomPositionRadiusPx = obj.optInt("randomPositionRadiusPx", 0).coerceIn(0, 300),
            autoStopMinutes = obj.optInt("autoStopMinutes", 0).coerceIn(0, 1440),
            autoStopSeconds = obj.optInt("autoStopSeconds", 0).coerceIn(0, 59)
        )
    }

    fun encodeSingle(c: SingleTargetConfig): JSONObject = JSONObject().apply {
        put("x", c.x.toDouble())
        put("y", c.y.toDouble())
        put("intervalMs", c.intervalMs)
        put("clickDurationMs", c.clickDurationMs)
        put("unlimited", c.unlimited)
        put("clickLimit", c.clickLimit)
        put("timing", encodeTiming(c.timing))
    }

    fun decodeSingle(obj: JSONObject?): SingleTargetConfig {
        if (obj == null) return SingleTargetConfig()
        return SingleTargetConfig(
            x = obj.optDouble("x", 540.0).toFloat(),
            y = obj.optDouble("y", 960.0).toFloat(),
            intervalMs = obj.optLong("intervalMs", 300L).coerceIn(10L, 3_600_000L),
            clickDurationMs = obj.optLong("clickDurationMs", 50L).coerceIn(10L, 10_000L),
            unlimited = obj.optBoolean("unlimited", true),
            clickLimit = obj.optInt("clickLimit", 100).coerceIn(1, 1_000_000),
            timing = decodeTiming(obj.optJSONObject("timing"))
        )
    }

    fun encodeClickTarget(t: ClickTarget): JSONObject = JSONObject().apply {
        put("id", t.id)
        put("label", t.label)
        put("x", t.x.toDouble())
        put("y", t.y.toDouble())
        put("intervalMs", t.intervalMs)
        put("clickDurationMs", t.clickDurationMs)
        put("enabled", t.enabled)
    }

    fun decodeClickTarget(obj: JSONObject): ClickTarget = ClickTarget(
        id = obj.optString("id").ifBlank { java.util.UUID.randomUUID().toString() },
        label = obj.optString("label", "Target"),
        x = obj.optDouble("x", 540.0).toFloat(),
        y = obj.optDouble("y", 860.0).toFloat(),
        intervalMs = obj.optLong("intervalMs", 400L).coerceIn(10L, 3_600_000L),
        clickDurationMs = obj.optLong("clickDurationMs", 50L).coerceIn(10L, 10_000L),
        enabled = obj.optBoolean("enabled", true)
    )

    fun encodeMultiProfile(p: MultiTargetProfile): JSONObject = JSONObject().apply {
        put("id", p.id)
        put("name", p.name)
        put("targets", JSONArray().apply { p.targets.forEach { put(encodeClickTarget(it)) } })
        put("repeatForever", p.repeatForever)
        put("repeatCount", p.repeatCount)
        put("timing", encodeTiming(p.timing))
        put("updatedAtMs", p.updatedAtMs)
    }

    fun decodeMultiProfile(obj: JSONObject): MultiTargetProfile {
        val arr = obj.optJSONArray("targets")
        val targets = buildList {
            if (arr != null) {
                for (i in 0 until arr.length()) {
                    arr.optJSONObject(i)?.let { add(decodeClickTarget(it)) }
                }
            }
        }
        return MultiTargetProfile(
            id = obj.optString("id").ifBlank { java.util.UUID.randomUUID().toString() },
            name = obj.optString("name", "Sequence").ifBlank { "Sequence" },
            targets = targets,
            repeatForever = obj.optBoolean("repeatForever", true),
            repeatCount = obj.optInt("repeatCount", 10).coerceIn(1, 1_000_000),
            timing = decodeTiming(obj.optJSONObject("timing")),
            updatedAtMs = obj.optLong("updatedAtMs", System.currentTimeMillis())
        )
    }

    fun encodeClickData(s: ClickDataSnapshot): String = JSONObject().apply {
        put("singleConfig", encodeSingle(s.singleConfig))
        put("multiProfiles", JSONArray().apply { s.multiProfiles.forEach { put(encodeMultiProfile(it)) } })
        put("activeMultiProfileId", s.activeMultiProfileId)
    }.toString(2)

    fun decodeClickData(raw: String): ClickDataSnapshot {
        val obj = JSONObject(raw)
        val single = decodeSingle(obj.optJSONObject("singleConfig"))
        val arr = obj.optJSONArray("multiProfiles")
        val profiles = buildList {
            if (arr != null) {
                for (i in 0 until arr.length()) {
                    arr.optJSONObject(i)?.let { add(decodeMultiProfile(it)) }
                }
            }
        }.ifEmpty { listOf(MultiTargetProfile()) }
        val activeId = obj.optString("activeMultiProfileId").takeIf { id ->
            profiles.any { it.id == id }
        } ?: profiles.first().id
        return ClickDataSnapshot(single, profiles, activeId)
    }

    fun encodeSwipePath(p: SwipePath): JSONObject = JSONObject().apply {
        put("id", p.id)
        put("label", p.label)
        put("startX", p.startX.toDouble())
        put("startY", p.startY.toDouble())
        put("endX", p.endX.toDouble())
        put("endY", p.endY.toDouble())
        put("durationMs", p.durationMs)
        put("delayAfterMs", p.delayAfterMs)
        put("enabled", p.enabled)
    }

    fun decodeSwipePath(obj: JSONObject): SwipePath = SwipePath(
        id = obj.optString("id").ifBlank { java.util.UUID.randomUUID().toString() },
        label = obj.optString("label", "Swipe"),
        startX = obj.optDouble("startX", 540.0).toFloat(),
        startY = obj.optDouble("startY", 1480.0).toFloat(),
        endX = obj.optDouble("endX", 540.0).toFloat(),
        endY = obj.optDouble("endY", 580.0).toFloat(),
        durationMs = obj.optLong("durationMs", 380L).coerceIn(50L, 10_000L),
        delayAfterMs = obj.optLong("delayAfterMs", 900L).coerceIn(50L, 3_600_000L),
        enabled = obj.optBoolean("enabled", true)
    )

    fun encodeSwipePreset(p: SwipePreset): JSONObject = JSONObject().apply {
        put("id", p.id)
        put("name", p.name)
        put("paths", JSONArray().apply { p.paths.forEach { put(encodeSwipePath(it)) } })
        put("repeatForever", p.repeatForever)
        put("repeatCount", p.repeatCount)
        put("timing", encodeTiming(p.timing))
        put("updatedAtMs", p.updatedAtMs)
    }

    fun decodeSwipePreset(obj: JSONObject): SwipePreset {
        val arr = obj.optJSONArray("paths")
        val paths = buildList {
            if (arr != null) {
                for (i in 0 until arr.length()) {
                    arr.optJSONObject(i)?.let { add(decodeSwipePath(it)) }
                }
            }
        }
        return SwipePreset(
            id = obj.optString("id").ifBlank { java.util.UUID.randomUUID().toString() },
            name = obj.optString("name", "Swipe Preset").ifBlank { "Swipe Preset" },
            paths = paths,
            repeatForever = obj.optBoolean("repeatForever", true),
            repeatCount = obj.optInt("repeatCount", 20).coerceIn(1, 1_000_000),
            timing = decodeTiming(obj.optJSONObject("timing")),
            updatedAtMs = obj.optLong("updatedAtMs", System.currentTimeMillis())
        )
    }

    fun encodeSwipeData(s: SwipeDataSnapshot): String = JSONObject().apply {
        put("presets", JSONArray().apply { s.presets.forEach { put(encodeSwipePreset(it)) } })
        put("activePresetId", s.activePresetId)
    }.toString(2)

    fun decodeSwipeData(raw: String): SwipeDataSnapshot {
        val obj = JSONObject(raw)
        val arr = obj.optJSONArray("presets")
        val presets = buildList {
            if (arr != null) {
                for (i in 0 until arr.length()) {
                    arr.optJSONObject(i)?.let { add(decodeSwipePreset(it)) }
                }
            }
        }.ifEmpty { listOf(SwipePreset()) }
        val activeId = obj.optString("activePresetId").takeIf { id ->
            presets.any { it.id == id }
        } ?: presets.first().id
        return SwipeDataSnapshot(presets, activeId)
    }

    fun encodeGesture(g: RecordedGesture): JSONObject = JSONObject().apply {
        put("id", g.id)
        put("name", g.name)
        put("sourceWidth", g.sourceWidth)
        put("sourceHeight", g.sourceHeight)
        put("repeatForever", g.repeatForever)
        put("repeatCount", g.repeatCount)
        put("loopDelayMs", g.loopDelayMs)
        put("speedMultiplier", g.speedMultiplier.toDouble())
        put("createdAtMs", g.createdAtMs)
        put("strokes", JSONArray().apply {
            g.strokes.forEach { stroke ->
                put(JSONObject().apply {
                    put("startDelayMs", stroke.startDelayMs)
                    put("durationMs", stroke.durationMs)
                    put("points", JSONArray().apply {
                        stroke.points.forEach { pt ->
                            put(JSONObject().apply {
                                put("x", pt.x.toDouble())
                                put("y", pt.y.toDouble())
                                put("t", pt.offsetMs)
                            })
                        }
                    })
                })
            }
        })
    }

    fun decodeGesture(obj: JSONObject): RecordedGesture {
        val sArr = obj.optJSONArray("strokes")
        val strokes = buildList {
            if (sArr != null) {
                for (i in 0 until sArr.length()) {
                    val sObj = sArr.optJSONObject(i) ?: continue
                    val pArr = sObj.optJSONArray("points")
                    val pts = buildList {
                        if (pArr != null) {
                            for (j in 0 until pArr.length()) {
                                val pObj = pArr.optJSONObject(j) ?: continue
                                add(
                                    GesturePoint(
                                        x = pObj.optDouble("x", 0.0).toFloat(),
                                        y = pObj.optDouble("y", 0.0).toFloat(),
                                        offsetMs = pObj.optLong("t", 0L)
                                    )
                                )
                            }
                        }
                    }
                    if (pts.isNotEmpty()) {
                        add(
                            GestureStroke(
                                points = pts,
                                startDelayMs = sObj.optLong("startDelayMs", 0L).coerceAtLeast(0L),
                                durationMs = sObj.optLong("durationMs", 60L).coerceIn(10L, 60_000L)
                            )
                        )
                    }
                }
            }
        }
        return RecordedGesture(
            id = obj.optString("id").ifBlank { java.util.UUID.randomUUID().toString() },
            name = obj.optString("name", "Recorded Gesture").ifBlank { "Recorded Gesture" },
            strokes = strokes,
            sourceWidth = obj.optInt("sourceWidth", 1080).coerceAtLeast(100),
            sourceHeight = obj.optInt("sourceHeight", 2400).coerceAtLeast(100),
            repeatForever = obj.optBoolean("repeatForever", false),
            repeatCount = obj.optInt("repeatCount", 1).coerceIn(1, 10_000),
            loopDelayMs = obj.optLong("loopDelayMs", 500L).coerceIn(50L, 600_000L),
            speedMultiplier = obj.optDouble("speedMultiplier", 1.0).toFloat().coerceIn(0.25f, 4.0f),
            createdAtMs = obj.optLong("createdAtMs", System.currentTimeMillis())
        )
    }

    fun encodeGestures(list: List<RecordedGesture>): String = JSONArray().apply {
        list.forEach { put(encodeGesture(it)) }
    }.toString(2)

    fun decodeGestures(raw: String): List<RecordedGesture> {
        val arr = JSONArray(raw)
        return buildList {
            for (i in 0 until arr.length()) {
                arr.optJSONObject(i)?.let { g ->
                    val decoded = decodeGesture(g)
                    if (decoded.strokes.isNotEmpty()) add(decoded)
                }
            }
        }
    }

    fun encodeHistory(list: List<SessionRecord>): String = JSONArray().apply {
        list.forEach { r ->
            put(JSONObject().apply {
                put("id", r.id)
                put("mode", r.mode.name)
                put("profileName", r.profileName)
                put("actionCount", r.actionCount)
                put("interruptedCount", r.interruptedCount)
                put("durationMs", r.durationMs)
                put("startedAtMs", r.startedAtMs)
                put("outcome", r.outcome.name)
            })
        }
    }.toString(2)

    fun decodeHistory(raw: String): List<SessionRecord> {
        val arr = JSONArray(raw)
        return buildList {
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val mode = runCatching { AutomationMode.valueOf(obj.optString("mode")) }
                    .getOrDefault(AutomationMode.SINGLE_TARGET)
                val outcome = runCatching { SessionOutcome.valueOf(obj.optString("outcome")) }
                    .getOrDefault(SessionOutcome.STOPPED)
                add(
                    SessionRecord(
                        id = obj.optString("id").ifBlank { java.util.UUID.randomUUID().toString() },
                        mode = mode,
                        profileName = obj.optString("profileName", mode.label),
                        actionCount = obj.optInt("actionCount", 0).coerceAtLeast(0),
                        interruptedCount = obj.optInt("interruptedCount", 0).coerceAtLeast(0),
                        durationMs = obj.optLong("durationMs", 0L).coerceAtLeast(0L),
                        startedAtMs = obj.optLong("startedAtMs", System.currentTimeMillis()),
                        outcome = outcome
                    )
                )
            }
        }
    }

    fun encodeSettings(s: AppSettings): JSONObject = JSONObject().apply {
        put("themeMode", s.themeMode.name)
        put("hapticFeedback", s.hapticFeedback)
        put("soundFeedback", s.soundFeedback)
        put("panelOpacity", s.panelOpacity.toDouble())
        put("panelSize", s.panelSize.name)
        put("defaultClickIntervalMs", s.defaultClickIntervalMs)
        put("defaultClickDurationMs", s.defaultClickDurationMs)
        put("defaultSwipeDurationMs", s.defaultSwipeDurationMs)
        put("keepScreenOn", s.keepScreenOn)
    }

    fun decodeSettings(obj: JSONObject?, current: AppSettings = AppSettings()): AppSettings {
        if (obj == null) return current
        return current.copy(
            themeMode = runCatching { ThemeMode.valueOf(obj.optString("themeMode")) }
                .getOrDefault(current.themeMode),
            hapticFeedback = obj.optBoolean("hapticFeedback", current.hapticFeedback),
            soundFeedback = obj.optBoolean("soundFeedback", current.soundFeedback),
            panelOpacity = obj.optDouble("panelOpacity", current.panelOpacity.toDouble())
                .toFloat().coerceIn(0.3f, 1.0f),
            panelSize = runCatching { FloatingPanelSize.valueOf(obj.optString("panelSize")) }
                .getOrDefault(current.panelSize),
            defaultClickIntervalMs = obj.optLong("defaultClickIntervalMs", current.defaultClickIntervalMs)
                .coerceIn(10L, 60_000L),
            defaultClickDurationMs = obj.optLong("defaultClickDurationMs", current.defaultClickDurationMs)
                .coerceIn(10L, 5_000L),
            defaultSwipeDurationMs = obj.optLong("defaultSwipeDurationMs", current.defaultSwipeDurationMs)
                .coerceIn(50L, 10_000L),
            keepScreenOn = obj.optBoolean("keepScreenOn", current.keepScreenOn)
        )
    }

    fun encodeBackup(b: AppBackup): String = JSONObject().apply {
        put("schemaVersion", b.schemaVersion)
        put("exportedAtMs", b.exportedAtMs)
        put("app", "Auto Clicker Pro")
        put("settings", encodeSettings(b.settings))
        put("singleConfig", encodeSingle(b.singleConfig))
        put("multiProfiles", JSONArray().apply { b.multiProfiles.forEach { put(encodeMultiProfile(it)) } })
        put("swipePresets", JSONArray().apply { b.swipePresets.forEach { put(encodeSwipePreset(it)) } })
        put("recordedGestures", JSONArray().apply { b.recordedGestures.forEach { put(encodeGesture(it)) } })
    }.toString(2)

    fun decodeBackup(raw: String, currentSettings: AppSettings): AppBackup {
        val obj = JSONObject(raw)
        val multiArr = obj.optJSONArray("multiProfiles")
        val multis = buildList {
            if (multiArr != null) {
                for (i in 0 until multiArr.length()) {
                    multiArr.optJSONObject(i)?.let { add(decodeMultiProfile(it)) }
                }
            }
        }
        val swipeArr = obj.optJSONArray("swipePresets")
        val swipes = buildList {
            if (swipeArr != null) {
                for (i in 0 until swipeArr.length()) {
                    swipeArr.optJSONObject(i)?.let { add(decodeSwipePreset(it)) }
                }
            }
        }
        val gestArr = obj.optJSONArray("recordedGestures")
        val gestures = buildList {
            if (gestArr != null) {
                for (i in 0 until gestArr.length()) {
                    gestArr.optJSONObject(i)?.let {
                        val g = decodeGesture(it)
                        if (g.strokes.isNotEmpty()) add(g)
                    }
                }
            }
        }
        return AppBackup(
            schemaVersion = obj.optInt("schemaVersion", 1),
            exportedAtMs = obj.optLong("exportedAtMs", System.currentTimeMillis()),
            settings = decodeSettings(obj.optJSONObject("settings"), currentSettings),
            singleConfig = decodeSingle(obj.optJSONObject("singleConfig")),
            multiProfiles = multis,
            swipePresets = swipes,
            recordedGestures = gestures
        )
    }
}
