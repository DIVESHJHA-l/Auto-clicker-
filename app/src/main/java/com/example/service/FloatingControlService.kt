package com.example.service

import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.content.res.Configuration
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.os.Build
import android.os.IBinder
import android.text.TextUtils
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.example.AppContainer
import com.example.AutoClickerApp
import com.example.MainActivity
import com.example.R
import com.example.data.GestureRecorder
import com.example.engine.AutomationEngine
import com.example.model.AppSettings
import com.example.model.AutomationMode
import com.example.model.EngineState
import com.example.model.EngineStatus
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs

/**
 * Foreground service hosting the movable floating control panel, draggable click targets,
 * draggable swipe start/end handles, directional swipe line canvas, and the translucent
 * gesture recording capture layer.
 */
class FloatingControlService : Service() {

    private lateinit var container: AppContainer
    private lateinit var windowManager: WindowManager
    private lateinit var notificationManager: NotificationManager
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private var panelContainer: LinearLayout? = null
    private var panelParams: WindowManager.LayoutParams? = null
    private var bodyControlsLayout: LinearLayout? = null
    private var modeLabelView: TextView? = null
    private var counterView: TextView? = null
    private var primaryActionBtn: OverlayIconView? = null
    private var stopActionBtn: OverlayIconView? = null
    private var addActionBtn: OverlayIconView? = null
    private var hideActionBtn: OverlayIconView? = null
    private var recordActionBtn: OverlayIconView? = null
    private var collapseActionBtn: OverlayIconView? = null

    private var isCollapsed = false
    private var targetsHidden = false
    private var lastAppliedScale = 1f
    private var lastPulseTs = 0L

    private val targetViews = LinkedHashMap<String, Pair<TargetMarkerView, WindowManager.LayoutParams>>()
    private var swipeLinesView: SwipeLinesOverlayView? = null

    private var captureOverlay: GestureCaptureOverlayView? = null
    private var captureToolbar: LinearLayout? = null
    private var captureStatusText: TextView? = null
    private var captureSession: GestureRecorder.CaptureSession? = null

    private var lastNotifState: EngineStatus? = null
    private var lastNotifActions: Int = -1
    private var lastNotifCountdown: Int = -1

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        container = AutoClickerApp.from(this)
        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager
        notificationManager = getSystemService(NOTIFICATION_SERVICE) as NotificationManager
        ensureNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val action = intent?.action ?: ACTION_SHOW_OVERLAY

        if (action == ACTION_HIDE_OVERLAY) {
            container.automationEngine.stop()
            stopSelf()
            return START_NOT_STICKY
        }

        if (!PermissionHelper.canDrawOverlays(this)) {
            Toast.makeText(this, "Grant Display over other apps to use floating controls.", Toast.LENGTH_SHORT).show()
            stopSelf()
            return START_NOT_STICKY
        }

        startAsForeground(buildNotification(container.automationEngine.state.value))

        when (action) {
            ACTION_SHOW_OVERLAY -> {
                val modeName = intent?.getStringExtra(EXTRA_MODE)
                val mode = modeName?.let { runCatching { AutomationMode.valueOf(it) }.getOrNull() }
                if (mode != null) ServiceBridge.setOverlayMode(mode)
                intent?.getStringExtra(EXTRA_GESTURE_ID)?.let { container.gestureRecorder.selectGesture(it) }
                ensurePanelAttached()
                startObserversIfNeeded()
                ServiceBridge.setOverlayVisible(true)
                rebuildTargets()
                if (intent?.getBooleanExtra(EXTRA_AUTO_START, false) == true) {
                    handleStartOrTogglePause()
                }
            }
            ACTION_START_RECORDING -> {
                ServiceBridge.setOverlayMode(AutomationMode.GESTURE_REPLAY)
                ensurePanelAttached()
                startObserversIfNeeded()
                ServiceBridge.setOverlayVisible(true)
                openGestureCaptureOverlay()
            }
            ACTION_TOGGLE_START_PAUSE -> {
                handleStartOrTogglePause()
            }
            ACTION_STOP_ENGINE -> {
                container.automationEngine.stop()
            }
        }
        return START_STICKY
    }

    private var observersStarted = false

    private fun startObserversIfNeeded() {
        if (observersStarted) return
        observersStarted = true

        serviceScope.launch {
            container.automationEngine.state.collectLatest { state ->
                updatePanelForEngine(state)
                updateNotificationIfNeeded(state)
                syncTargetTouchability(state.isActive)
                if (state.lastPulseTimestampMs > lastPulseTs && state.lastPulseTargetId != null) {
                    lastPulseTs = state.lastPulseTimestampMs
                    targetViews[state.lastPulseTargetId]?.first?.triggerPulse()
                    targetViews["${state.lastPulseTargetId}_s"]?.first?.triggerPulse()
                }
                state.lastError?.let { msg ->
                    Toast.makeText(this@FloatingControlService, msg, Toast.LENGTH_SHORT).show()
                    container.automationEngine.clearError()
                }
            }
        }

        serviceScope.launch {
            container.settingsManager.settings.collectLatest { settings ->
                applyPanelSettings(settings)
            }
        }

        serviceScope.launch {
            combine(
                ServiceBridge.overlayMode,
                container.clickManager.state,
                container.swipeManager.state
            ) { mode, clickSnap, swipeSnap ->
                val geomKey = when (mode) {
                    AutomationMode.SINGLE_TARGET -> "S:${clickSnap.singleConfig.x.toInt()},${clickSnap.singleConfig.y.toInt()}"
                    AutomationMode.MULTI_TARGET -> "M:" + clickSnap.activeMultiProfile.targets.joinToString("|") {
                        "${it.id},${it.x.toInt()},${it.y.toInt()},${it.enabled}"
                    }
                    AutomationMode.AUTO_SWIPE -> "W:" + swipeSnap.activePreset.paths.joinToString("|") {
                        "${it.id},${it.startX.toInt()},${it.startY.toInt()},${it.endX.toInt()},${it.endY.toInt()},${it.enabled}"
                    }
                    AutomationMode.GESTURE_REPLAY -> "G"
                }
                mode to geomKey
            }.distinctUntilChanged().collectLatest { (mode, _) ->
                updateModeLabel(mode)
                rebuildTargets()
            }
        }
    }

    private fun ensureNotificationChannel() {
        val channel = NotificationChannel(
            CHANNEL_ID,
            getString(R.string.notif_channel_name),
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = getString(R.string.notif_channel_desc)
            setShowBadge(false)
        }
        notificationManager.createNotificationChannel(channel)
    }

    private fun startAsForeground(notification: Notification) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(NOTIF_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else {
            startForeground(NOTIF_ID, notification)
        }
    }

    private fun buildNotification(state: EngineState): Notification {
        val openAppIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val title = when (state.status) {
            EngineStatus.RUNNING -> getString(R.string.notif_title_running, state.activeMode.label)
            EngineStatus.PAUSED -> getString(R.string.notif_title_paused, state.activeMode.label)
            EngineStatus.COUNTDOWN -> getString(R.string.notif_title_countdown, state.countdownRemainingSec, state.activeMode.label)
            EngineStatus.IDLE, EngineStatus.STOPPING -> getString(R.string.notif_title_ready)
        }
        val body = getString(R.string.notif_body_stats, state.completedActions)

        val builder = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_clicker)
            .setContentTitle(title)
            .setContentText(body)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setContentIntent(openAppIntent)
            .setPriority(NotificationCompat.PRIORITY_LOW)

        if (state.status == EngineStatus.RUNNING || state.status == EngineStatus.PAUSED) {
            val toggleLabel = if (state.status == EngineStatus.RUNNING) {
                getString(R.string.notif_action_pause)
            } else {
                getString(R.string.notif_action_resume)
            }
            val toggleIntent = servicePendingIntent(ACTION_TOGGLE_START_PAUSE, 1)
            val stopIntent = servicePendingIntent(ACTION_STOP_ENGINE, 2)
            builder.addAction(0, toggleLabel, toggleIntent)
            builder.addAction(0, getString(R.string.notif_action_stop), stopIntent)
        } else {
            val closeIntent = servicePendingIntent(ACTION_HIDE_OVERLAY, 3)
            builder.addAction(0, getString(R.string.notif_action_close), closeIntent)
        }
        return builder.build()
    }

    private fun servicePendingIntent(action: String, code: Int): PendingIntent {
        val intent = Intent(this, FloatingControlService::class.java).setAction(action)
        return PendingIntent.getService(
            this,
            code,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun updateNotificationIfNeeded(state: EngineState) {
        val shouldUpdate = state.status != lastNotifState ||
            state.countdownRemainingSec != lastNotifCountdown ||
            (state.completedActions - lastNotifActions >= 10) ||
            (state.completedActions == 0 && lastNotifActions != 0)
        if (!shouldUpdate) return
        lastNotifState = state.status
        lastNotifActions = state.completedActions
        lastNotifCountdown = state.countdownRemainingSec
        runCatching { notificationManager.notify(NOTIF_ID, buildNotification(state)) }
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun ensurePanelAttached() {
        if (panelContainer != null) return
        val settings = container.settingsManager.settings.value
        lastAppliedScale = settings.panelSize.scale
        val scale = lastAppliedScale

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            val pad = (6f * scale).dpToPx(this@FloatingControlService)
            setPadding(pad, pad, pad, pad)
            background = makeRoundedDrawable(
                fillColor = OverlayPalette.panelBg,
                radiusPx = (24f * scale).dpToPx(this@FloatingControlService).toFloat(),
                strokeColor = OverlayPalette.panelBorder,
                strokeWidthPx = 1.4f.dpToPx(this@FloatingControlService)
            )
            elevation = 14f
            alpha = settings.panelOpacity.coerceIn(0.3f, 1.0f)
        }

        val btnPx = (40f * scale).dpToPx(this)
        val gapPx = (5f * scale).dpToPx(this)

        // Drag handle
        val dragHandle = OverlayIconView(this, OverlayGlyph.DRAG, OverlayPalette.muted).apply {
            contentDescription = "Drag floating panel"
            layoutParams = LinearLayout.LayoutParams(btnPx, (22f * scale).dpToPx(this@FloatingControlService))
        }
        root.addView(dragHandle)

        // Mode tag pill
        val modeText = TextView(this).apply {
            text = ServiceBridge.overlayMode.value.shortLabel.uppercase(Locale.US)
            textSize = 8.5f * scale
            setTextColor(OverlayPalette.cyan)
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            gravity = Gravity.CENTER
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
            setPadding(4, 0, 4, 2)
        }
        modeLabelView = modeText
        root.addView(modeText)

        // Live click counter
        val counter = TextView(this).apply {
            text = "0"
            textSize = 11.5f * scale
            setTextColor(OverlayPalette.white)
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            gravity = Gravity.CENTER
            maxLines = 1
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = gapPx }
        }
        counterView = counter
        root.addView(counter)

        // Primary Start/Pause/Resume button
        val playBtn = createPanelButton(OverlayGlyph.PLAY, OverlayPalette.darkInk, btnPx, gapPx, "Start automation").apply {
            background = makeGradientCircle(OverlayPalette.cyan, OverlayPalette.emerald)
            setOnClickListener { handleStartOrTogglePause() }
        }
        primaryActionBtn = playBtn
        root.addView(playBtn)

        // Collapsible secondary controls
        val body = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            visibility = if (isCollapsed) View.GONE else View.VISIBLE
        }

        val stopBtn = createPanelButton(OverlayGlyph.STOP, OverlayPalette.rose, btnPx, gapPx, "Stop automation").apply {
            background = makeGradientCircle(Color.parseColor("#33FF4D6D"), Color.parseColor("#1AFF4D6D"))
            setOnClickListener { container.automationEngine.stop() }
        }
        stopActionBtn = stopBtn
        body.addView(stopBtn)

        val addBtn = createPanelButton(OverlayGlyph.ADD, OverlayPalette.white, btnPx, gapPx, "Add target").apply {
            background = makeGradientCircle(OverlayPalette.violet, OverlayPalette.blue)
            setOnClickListener { handleAddMarker() }
        }
        addActionBtn = addBtn
        body.addView(addBtn)

        val recBtn = createPanelButton(OverlayGlyph.RECORD, OverlayPalette.rose, btnPx, gapPx, "Record gesture").apply {
            background = makeGradientCircle(OverlayPalette.btnSurface, OverlayPalette.btnSurface)
            setOnClickListener { openGestureCaptureOverlay() }
        }
        recordActionBtn = recBtn
        body.addView(recBtn)

        val hideBtn = createPanelButton(OverlayGlyph.EYE, OverlayPalette.white, btnPx, gapPx, "Hide or show targets").apply {
            background = makeGradientCircle(OverlayPalette.btnSurface, OverlayPalette.btnSurface)
            setOnClickListener {
                targetsHidden = !targetsHidden
                ServiceBridge.setTargetsHidden(targetsHidden)
                hideBtnUpdate()
                rebuildTargets()
            }
        }
        hideActionBtn = hideBtn
        body.addView(hideBtn)

        val homeBtn = createPanelButton(OverlayGlyph.HOME, OverlayPalette.muted, btnPx, gapPx, "Open Auto Clicker Pro").apply {
            background = makeGradientCircle(OverlayPalette.btnSurface, OverlayPalette.btnSurface)
            setOnClickListener {
                val i = Intent(this@FloatingControlService, MainActivity::class.java)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                startActivity(i)
            }
        }
        body.addView(homeBtn)

        val closeBtn = createPanelButton(OverlayGlyph.CLOSE, OverlayPalette.muted, btnPx, gapPx, "Close floating panel").apply {
            background = makeGradientCircle(OverlayPalette.btnSurface, OverlayPalette.btnSurface)
            setOnClickListener {
                container.automationEngine.stop()
                stopSelf()
            }
        }
        body.addView(closeBtn)

        bodyControlsLayout = body
        root.addView(body)

        // Expand/collapse button
        val collapseBtn = createPanelButton(
            if (isCollapsed) OverlayGlyph.EXPAND else OverlayGlyph.COLLAPSE,
            OverlayPalette.cyan,
            btnPx,
            0,
            "Expand or collapse panel"
        ).apply {
            layoutParams = LinearLayout.LayoutParams(btnPx, (30f * scale).dpToPx(this@FloatingControlService))
            setOnClickListener {
                isCollapsed = !isCollapsed
                bodyControlsLayout?.visibility = if (isCollapsed) View.GONE else View.VISIBLE
                setGlyph(if (isCollapsed) OverlayGlyph.EXPAND else OverlayGlyph.COLLAPSE, OverlayPalette.cyan)
            }
        }
        collapseActionBtn = collapseBtn
        root.addView(collapseBtn)

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = 12f.dpToPx(this@FloatingControlService)
            y = 180f.dpToPx(this@FloatingControlService)
        }

        attachDragListener(dragHandle, root, params)
        attachDragListener(modeText, root, params)
        attachDragListener(counter, root, params)

        runCatching {
            windowManager.addView(root, params)
            panelContainer = root
            panelParams = params
            updateModeLabel(ServiceBridge.overlayMode.value)
        }.onFailure {
            stopSelf()
        }
    }

    private fun createPanelButton(
        glyph: OverlayGlyph,
        tint: Int,
        sizePx: Int,
        bottomMarginPx: Int,
        description: String
    ): OverlayIconView = OverlayIconView(this, glyph, tint).apply {
        contentDescription = description
        layoutParams = LinearLayout.LayoutParams(sizePx, sizePx).apply {
            bottomMargin = bottomMarginPx
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun attachDragListener(
        handle: View,
        targetView: View,
        params: WindowManager.LayoutParams
    ) {
        var initX = 0
        var initY = 0
        var downRawX = 0f
        var downRawY = 0f
        handle.setOnTouchListener { _, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    initX = params.x
                    initY = params.y
                    downRawX = event.rawX
                    downRawY = event.rawY
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val bounds = container.currentDisplayBounds()
                    val maxX = (bounds.width - targetView.width).coerceAtLeast(0)
                    val maxY = (bounds.height - targetView.height).coerceAtLeast(0)
                    params.x = (initX + (event.rawX - downRawX).toInt()).coerceIn(0, maxX)
                    params.y = (initY + (event.rawY - downRawY).toInt()).coerceIn(0, maxY)
                    runCatching { windowManager.updateViewLayout(targetView, params) }
                    true
                }
                else -> false
            }
        }
    }

    private fun applyPanelSettings(settings: AppSettings) {
        val root = panelContainer ?: return
        root.alpha = settings.panelOpacity.coerceIn(0.3f, 1.0f)
        val params = panelParams
        if (params != null) {
            val wantKeepOn = settings.keepScreenOn && container.automationEngine.state.value.isActive
            val hasKeepOn = (params.flags and WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON) != 0
            if (wantKeepOn != hasKeepOn) {
                params.flags = if (wantKeepOn) {
                    params.flags or WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON
                } else {
                    params.flags and WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON.inv()
                }
                runCatching { windowManager.updateViewLayout(root, params) }
            }
        }
        if (abs(settings.panelSize.scale - lastAppliedScale) > 0.01f) {
            val savedX = panelParams?.x ?: 12f.dpToPx(this)
            val savedY = panelParams?.y ?: 180f.dpToPx(this)
            removePanelOnly()
            ensurePanelAttached()
            panelParams?.let { p ->
                p.x = savedX
                p.y = savedY
                panelContainer?.let { v -> runCatching { windowManager.updateViewLayout(v, p) } }
            }
            updatePanelForEngine(container.automationEngine.state.value)
        }
    }

    private fun updateModeLabel(mode: AutomationMode) {
        modeLabelView?.text = mode.shortLabel.uppercase(Locale.US)
        val showAdd = mode == AutomationMode.MULTI_TARGET || mode == AutomationMode.AUTO_SWIPE
        addActionBtn?.visibility = if (showAdd) View.VISIBLE else View.GONE
        val showHide = mode != AutomationMode.GESTURE_REPLAY
        hideActionBtn?.visibility = if (showHide) View.VISIBLE else View.GONE
        recordActionBtn?.visibility = if (mode == AutomationMode.GESTURE_REPLAY) View.VISIBLE else View.GONE
    }

    private fun hideBtnUpdate() {
        hideActionBtn?.setGlyph(
            if (targetsHidden) OverlayGlyph.EYE_OFF else OverlayGlyph.EYE,
            if (targetsHidden) OverlayPalette.amber else OverlayPalette.white
        )
    }

    private fun updatePanelForEngine(state: EngineState) {
        counterView?.text = when (state.status) {
            EngineStatus.COUNTDOWN -> if (state.countdownRemainingSec > 0) "${state.countdownRemainingSec}s" else "..."
            else -> formatCompactCount(state.completedActions)
        }
        val playBtn = primaryActionBtn ?: return
        when (state.status) {
            EngineStatus.RUNNING -> {
                playBtn.setGlyph(OverlayGlyph.PAUSE, OverlayPalette.darkInk)
                playBtn.background = makeGradientCircle(OverlayPalette.amber, Color.parseColor("#FF8800"))
                playBtn.contentDescription = "Pause automation"
            }
            EngineStatus.PAUSED -> {
                playBtn.setGlyph(OverlayGlyph.PLAY, OverlayPalette.darkInk)
                playBtn.background = makeGradientCircle(OverlayPalette.cyan, OverlayPalette.emerald)
                playBtn.contentDescription = "Resume automation"
            }
            EngineStatus.COUNTDOWN, EngineStatus.STOPPING -> {
                playBtn.setGlyph(OverlayGlyph.STOP, OverlayPalette.white)
                playBtn.background = makeGradientCircle(OverlayPalette.rose, OverlayPalette.violet)
                playBtn.contentDescription = "Cancel countdown"
            }
            EngineStatus.IDLE -> {
                playBtn.setGlyph(OverlayGlyph.PLAY, OverlayPalette.darkInk)
                playBtn.background = makeGradientCircle(OverlayPalette.cyan, OverlayPalette.emerald)
                playBtn.contentDescription = "Start automation"
            }
        }
        stopActionBtn?.alpha = if (state.isActive) 1.0f else 0.42f
        val scale = lastAppliedScale
        panelContainer?.background = makeRoundedDrawable(
            fillColor = OverlayPalette.panelBg,
            radiusPx = (24f * scale).dpToPx(this).toFloat(),
            strokeColor = if (state.status == EngineStatus.RUNNING) OverlayPalette.panelBorderActive else OverlayPalette.panelBorder,
            strokeWidthPx = (if (state.status == EngineStatus.RUNNING) 1.8f else 1.3f).dpToPx(this)
        )
    }

    private fun handleStartOrTogglePause() {
        val engine = container.automationEngine
        when (engine.state.value.status) {
            EngineStatus.RUNNING -> engine.pause()
            EngineStatus.PAUSED -> engine.resume()
            EngineStatus.COUNTDOWN -> engine.stop()
            EngineStatus.STOPPING -> Unit
            EngineStatus.IDLE -> {
                if (!ServiceBridge.isConnected()) {
                    Toast.makeText(this, "Enable Auto Clicker Pro in Accessibility Settings first.", Toast.LENGTH_LONG).show()
                    PermissionHelper.openAccessibilitySettings(this)
                    return
                }
                when (ServiceBridge.overlayMode.value) {
                    AutomationMode.SINGLE_TARGET -> {
                        engine.startSingleTarget(container.clickManager.state.value.singleConfig)
                    }
                    AutomationMode.MULTI_TARGET -> {
                        engine.startMultiTarget(container.clickManager.state.value.activeMultiProfile)
                    }
                    AutomationMode.AUTO_SWIPE -> {
                        engine.startAutoSwipe(container.swipeManager.state.value.activePreset)
                    }
                    AutomationMode.GESTURE_REPLAY -> {
                        val gesture = container.gestureRecorder.getGesture(
                            container.gestureRecorder.selectedGestureId.value
                        )
                        if (gesture == null) {
                            Toast.makeText(this, "Record a gesture first using the record button.", Toast.LENGTH_SHORT).show()
                        } else {
                            engine.startGestureReplay(gesture)
                        }
                    }
                }
            }
        }
    }

    private fun handleAddMarker() {
        if (container.automationEngine.state.value.isActive) return
        val bounds = container.currentDisplayBounds()
        val settings = container.settingsManager.settings.value
        when (ServiceBridge.overlayMode.value) {
            AutomationMode.MULTI_TARGET -> {
                val count = container.clickManager.state.value.activeMultiProfile.targets.size
                val jitterX = ((count % 3) - 1) * 90f
                val jitterY = ((count / 3 % 3) - 1) * 90f
                container.clickManager.addTargetToActiveProfile(
                    x = (bounds.width * 0.52f + jitterX).coerceIn(100f, (bounds.width - 100).toFloat()),
                    y = (bounds.height * 0.48f + jitterY).coerceIn(160f, (bounds.height - 160).toFloat()),
                    defaultIntervalMs = settings.defaultClickIntervalMs,
                    defaultDurationMs = settings.defaultClickDurationMs
                )
            }
            AutomationMode.AUTO_SWIPE -> {
                container.swipeManager.addPathToActivePreset(
                    width = bounds.width,
                    height = bounds.height,
                    defaultDurationMs = settings.defaultSwipeDurationMs
                )
            }
            else -> Unit
        }
    }

    private fun clearAllTargets() {
        targetViews.values.forEach { (view, _) -> runCatching { windowManager.removeView(view) } }
        targetViews.clear()
        swipeLinesView?.let { runCatching { windowManager.removeView(it) } }
        swipeLinesView = null
    }

    private fun rebuildTargets() {
        clearAllTargets()
        if (targetsHidden || captureOverlay != null) return
        val isRunning = container.automationEngine.state.value.isActive
        val markerSize = 54f.dpToPx(this)

        when (ServiceBridge.overlayMode.value) {
            AutomationMode.SINGLE_TARGET -> {
                val cfg = container.clickManager.state.value.singleConfig
                addTargetMarker(
                    key = AutomationEngine.SINGLE_TARGET_ID,
                    cx = cfg.x,
                    cy = cfg.y,
                    sizePx = markerSize,
                    badge = "",
                    enabled = true,
                    running = isRunning,
                    accent = OverlayPalette.cyan,
                    secondary = OverlayPalette.violet,
                    onMoved = { nx, ny -> container.clickManager.updateSinglePosition(nx, ny) }
                )
            }
            AutomationMode.MULTI_TARGET -> {
                val profile = container.clickManager.state.value.activeMultiProfile
                profile.targets.forEachIndexed { idx, target ->
                    addTargetMarker(
                        key = target.id,
                        cx = target.x,
                        cy = target.y,
                        sizePx = markerSize,
                        badge = "${idx + 1}",
                        enabled = target.enabled,
                        running = isRunning,
                        accent = OverlayPalette.cyan,
                        secondary = OverlayPalette.violet,
                        onMoved = { nx, ny -> container.clickManager.updateTargetPosition(target.id, nx, ny) },
                        onLongPress = {
                            container.clickManager.updateTarget(target.id) { it.copy(enabled = !it.enabled) }
                        }
                    )
                }
            }
            AutomationMode.AUTO_SWIPE -> {
                val preset = container.swipeManager.state.value.activePreset
                val lines = SwipeLinesOverlayView(this).apply { updatePaths(preset.paths) }
                val lineParams = WindowManager.LayoutParams(
                    WindowManager.LayoutParams.MATCH_PARENT,
                    WindowManager.LayoutParams.MATCH_PARENT,
                    WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                    WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                        WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                        WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                        WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
                    PixelFormat.TRANSLUCENT
                )
                runCatching {
                    windowManager.addView(lines, lineParams)
                    swipeLinesView = lines
                }
                val handleSize = 48f.dpToPx(this)
                preset.paths.forEachIndexed { idx, sp ->
                    val tag = idx + 1
                    addTargetMarker(
                        key = "${sp.id}_s",
                        cx = sp.startX,
                        cy = sp.startY,
                        sizePx = handleSize,
                        badge = "S$tag",
                        enabled = sp.enabled,
                        running = isRunning,
                        accent = OverlayPalette.cyan,
                        secondary = OverlayPalette.blue,
                        onMoved = { nx, ny ->
                            container.swipeManager.updatePath(sp.id) { it.copy(startX = nx, startY = ny) }
                        },
                        onDragging = { nx, ny ->
                            val live = container.swipeManager.state.value.activePreset.paths.map {
                                if (it.id == sp.id) it.copy(startX = nx, startY = ny) else it
                            }
                            swipeLinesView?.updatePaths(live)
                        }
                    )
                    addTargetMarker(
                        key = "${sp.id}_e",
                        cx = sp.endX,
                        cy = sp.endY,
                        sizePx = handleSize,
                        badge = "E$tag",
                        enabled = sp.enabled,
                        running = isRunning,
                        accent = OverlayPalette.violet,
                        secondary = OverlayPalette.rose,
                        onMoved = { nx, ny ->
                            container.swipeManager.updatePath(sp.id) { it.copy(endX = nx, endY = ny) }
                        },
                        onDragging = { nx, ny ->
                            val live = container.swipeManager.state.value.activePreset.paths.map {
                                if (it.id == sp.id) it.copy(endX = nx, endY = ny) else it
                            }
                            swipeLinesView?.updatePaths(live)
                        }
                    )
                }
            }
            AutomationMode.GESTURE_REPLAY -> Unit
        }

        // Keep control panel stacked above target markers
        bringPanelToFront()
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun addTargetMarker(
        key: String,
        cx: Float,
        cy: Float,
        sizePx: Int,
        badge: String,
        enabled: Boolean,
        running: Boolean,
        accent: Int,
        secondary: Int,
        onMoved: (Float, Float) -> Unit,
        onDragging: ((Float, Float) -> Unit)? = null,
        onLongPress: (() -> Unit)? = null
    ) {
        val view = TargetMarkerView(this, badge, accent, secondary).apply {
            isTargetEnabled = enabled
            isLockedRunning = running
        }
        val baseFlags = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
            WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS
        val flags = if (running) baseFlags or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE else baseFlags
        val half = sizePx / 2
        val params = WindowManager.LayoutParams(
            sizePx,
            sizePx,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            flags,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = cx.toInt() - half
            y = cy.toInt() - half
        }

        var downX = 0f
        var downY = 0f
        var startLpX = 0
        var startLpY = 0
        var moved = false
        var downTime = 0L
        view.setOnTouchListener { _, event ->
            if (container.automationEngine.state.value.isActive) return@setOnTouchListener false
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    downX = event.rawX
                    downY = event.rawY
                    startLpX = params.x
                    startLpY = params.y
                    moved = false
                    downTime = System.currentTimeMillis()
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = event.rawX - downX
                    val dy = event.rawY - downY
                    if (abs(dx) > 4f || abs(dy) > 4f) moved = true
                    val bounds = container.currentDisplayBounds()
                    val newCx = (startLpX + half + dx).coerceIn(20f, (bounds.width - 20).toFloat())
                    val newCy = (startLpY + half + dy).coerceIn(20f, (bounds.height - 20).toFloat())
                    params.x = newCx.toInt() - half
                    params.y = newCy.toInt() - half
                    runCatching { windowManager.updateViewLayout(view, params) }
                    onDragging?.invoke(newCx, newCy)
                    true
                }
                MotionEvent.ACTION_UP -> {
                    if (moved) {
                        onMoved((params.x + half).toFloat(), (params.y + half).toFloat())
                    } else if (System.currentTimeMillis() - downTime > 520L) {
                        onLongPress?.invoke()
                    }
                    true
                }
                else -> false
            }
        }

        runCatching {
            windowManager.addView(view, params)
            targetViews[key] = view to params
        }
    }

    private fun syncTargetTouchability(running: Boolean) {
        targetViews.values.forEach { (view, params) ->
            view.isLockedRunning = running
            val isNotTouchable = (params.flags and WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE) != 0
            if (running != isNotTouchable) {
                params.flags = if (running) {
                    params.flags or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
                } else {
                    params.flags and WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE.inv()
                }
                runCatching { windowManager.updateViewLayout(view, params) }
            }
        }
    }

    private fun bringPanelToFront() {
        val root = panelContainer ?: return
        val params = panelParams ?: return
        runCatching {
            windowManager.removeView(root)
            windowManager.addView(root, params)
        }
    }

    private fun openGestureCaptureOverlay() {
        if (captureOverlay != null) return
        container.automationEngine.stop()
        clearAllTargets()
        panelContainer?.visibility = View.GONE

        val session = GestureRecorder.CaptureSession()
        captureSession = session
        val overlay = GestureCaptureOverlayView(this, session) { count ->
            captureStatusText?.text = if (count == 0) {
                "REC • Tap or swipe"
            } else {
                "REC • $count gesture${if (count == 1) "" else "s"}"
            }
        }
        val overlayParams = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT
        )

        val toolbar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            val ph = 14f.dpToPx(this@FloatingControlService)
            val pv = 10f.dpToPx(this@FloatingControlService)
            setPadding(ph, pv, ph, pv)
            background = makeRoundedDrawable(
                fillColor = OverlayPalette.panelBg,
                radiusPx = 28f.dpToPx(this@FloatingControlService).toFloat(),
                strokeColor = OverlayPalette.rose,
                strokeWidthPx = 1.6f.dpToPx(this@FloatingControlService)
            )
            elevation = 18f
        }

        val status = TextView(this).apply {
            text = "REC • Tap or swipe"
            textSize = 12f
            setTextColor(OverlayPalette.white)
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            setPadding(0, 0, 14f.dpToPx(this@FloatingControlService), 0)
        }
        captureStatusText = status
        toolbar.addView(status)

        toolbar.addView(makeToolbarChip(getString(R.string.overlay_rec_undo), OverlayPalette.btnSurface, OverlayPalette.white) {
            session.undoLast()
            overlay.invalidate()
            val c = session.strokes.size
            captureStatusText?.text = if (c == 0) "REC • Tap or swipe" else "REC • $c gesture${if (c == 1) "" else "s"}"
        })
        toolbar.addView(makeToolbarChip(getString(R.string.overlay_rec_cancel), OverlayPalette.btnSurface, OverlayPalette.muted) {
            closeGestureCaptureOverlay()
        })
        toolbar.addView(makeToolbarChip(getString(R.string.overlay_rec_save), OverlayPalette.emerald, OverlayPalette.darkInk) {
            val strokes = session.strokes
            if (strokes.isEmpty()) {
                Toast.makeText(this, "Trace at least one tap or swipe first.", Toast.LENGTH_SHORT).show()
            } else {
                val bounds = container.currentDisplayBounds()
                val stamp = SimpleDateFormat("HH:mm:ss", Locale.US).format(Date())
                val name = getString(R.string.overlay_rec_default_name, stamp)
                container.gestureRecorder.saveRecording(name, strokes, bounds.width, bounds.height)
                Toast.makeText(this, "Saved \"$name\" (${strokes.size} strokes)", Toast.LENGTH_SHORT).show()
                closeGestureCaptureOverlay()
            }
        })

        val barParams = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
            y = 48f.dpToPx(this@FloatingControlService)
        }

        runCatching {
            windowManager.addView(overlay, overlayParams)
            windowManager.addView(toolbar, barParams)
            captureOverlay = overlay
            captureToolbar = toolbar
        }.onFailure {
            closeGestureCaptureOverlay()
        }
    }

    private fun makeToolbarChip(label: String, bgColor: Int, textColor: Int, onClick: () -> Unit): TextView {
        return TextView(this).apply {
            text = label
            textSize = 12f
            setTextColor(textColor)
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            val ph = 12f.dpToPx(this@FloatingControlService)
            val pv = 8f.dpToPx(this@FloatingControlService)
            setPadding(ph, pv, ph, pv)
            background = makeRoundedDrawable(bgColor, 18f.dpToPx(this@FloatingControlService).toFloat())
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { marginStart = 6f.dpToPx(this@FloatingControlService) }
            setOnClickListener { onClick() }
        }
    }

    private fun closeGestureCaptureOverlay() {
        captureToolbar?.let { runCatching { windowManager.removeView(it) } }
        captureOverlay?.let { runCatching { windowManager.removeView(it) } }
        captureToolbar = null
        captureOverlay = null
        captureStatusText = null
        captureSession = null
        panelContainer?.visibility = View.VISIBLE
        rebuildTargets()
    }

    private fun removePanelOnly() {
        panelContainer?.let { runCatching { windowManager.removeView(it) } }
        panelContainer = null
        panelParams = null
        bodyControlsLayout = null
        modeLabelView = null
        counterView = null
        primaryActionBtn = null
        stopActionBtn = null
        addActionBtn = null
        hideActionBtn = null
        recordActionBtn = null
        collapseActionBtn = null
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        val bounds = container.currentDisplayBounds()
        panelParams?.let { params ->
            panelContainer?.let { view ->
                params.x = params.x.coerceIn(0, (bounds.width - view.width).coerceAtLeast(0))
                params.y = params.y.coerceIn(0, (bounds.height - view.height).coerceAtLeast(0))
                runCatching { windowManager.updateViewLayout(view, params) }
            }
        }
        rebuildTargets()
    }

    override fun onDestroy() {
        closeGestureCaptureOverlay()
        clearAllTargets()
        removePanelOnly()
        ServiceBridge.setOverlayVisible(false)
        serviceScope.cancel()
        super.onDestroy()
    }

    private fun formatCompactCount(count: Int): String = when {
        count >= 1_000_000 -> String.format(Locale.US, "%.1fM", count / 1_000_000f)
        count >= 10_000 -> String.format(Locale.US, "%.1fK", count / 1_000f)
        else -> count.toString()
    }

    companion object {
        private const val CHANNEL_ID = "auto_clicker_control_channel"
        private const val NOTIF_ID = 4091

        const val ACTION_SHOW_OVERLAY = "com.example.action.SHOW_OVERLAY"
        const val ACTION_HIDE_OVERLAY = "com.example.action.HIDE_OVERLAY"
        const val ACTION_TOGGLE_START_PAUSE = "com.example.action.TOGGLE_START_PAUSE"
        const val ACTION_STOP_ENGINE = "com.example.action.STOP_ENGINE"
        const val ACTION_START_RECORDING = "com.example.action.START_RECORDING"

        const val EXTRA_MODE = "extra_mode"
        const val EXTRA_GESTURE_ID = "extra_gesture_id"
        const val EXTRA_AUTO_START = "extra_auto_start"

        fun show(
            context: Context,
            mode: AutomationMode,
            gestureId: String? = null,
            autoStart: Boolean = false
        ) {
            val intent = Intent(context, FloatingControlService::class.java).apply {
                action = ACTION_SHOW_OVERLAY
                putExtra(EXTRA_MODE, mode.name)
                if (gestureId != null) putExtra(EXTRA_GESTURE_ID, gestureId)
                putExtra(EXTRA_AUTO_START, autoStart)
            }
            ContextCompat.startForegroundService(context, intent)
        }

        fun startRecording(context: Context) {
            val intent = Intent(context, FloatingControlService::class.java).apply {
                action = ACTION_START_RECORDING
            }
            ContextCompat.startForegroundService(context, intent)
        }

        fun hide(context: Context) {
            val intent = Intent(context, FloatingControlService::class.java).apply {
                action = ACTION_HIDE_OVERLAY
            }
            runCatching { context.stopService(intent) }
        }
    }
}
