package com.example

import android.app.Application
import android.content.Context
import android.os.Build
import android.util.DisplayMetrics
import android.view.WindowManager
import com.example.data.BackupManager
import com.example.data.ClickManager
import com.example.data.GestureRecorder
import com.example.data.HistoryManager
import com.example.data.SettingsManager
import com.example.data.SwipeManager
import com.example.engine.AndroidFeedbackPlayer
import com.example.engine.AutomationEngine
import com.example.engine.ScreenBounds
import com.example.service.ServiceBridge
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

class AppContainer(context: Context) {
    val appContext: Context = context.applicationContext
    val appScope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    val initialBounds: ScreenBounds = readWindowBounds(appContext)

    val settingsManager = SettingsManager(appContext, appScope)
    val clickManager = ClickManager(appContext.filesDir, appScope, initialBounds.width, initialBounds.height)
    val swipeManager = SwipeManager(appContext.filesDir, appScope, initialBounds.width, initialBounds.height)
    val gestureRecorder = GestureRecorder(appContext.filesDir, appScope)
    val historyManager = HistoryManager(appContext.filesDir, appScope)

    val backupManager = BackupManager(
        context = appContext,
        settingsManager = settingsManager,
        clickManager = clickManager,
        swipeManager = swipeManager,
        gestureRecorder = gestureRecorder
    )

    val feedbackPlayer = AndroidFeedbackPlayer(appContext) { settingsManager.settings.value }

    val automationEngine = AutomationEngine(
        dispatcher = ServiceBridge,
        onSessionRecorded = { record -> historyManager.recordSession(record) },
        feedback = feedbackPlayer
    )

    init {
        ServiceBridge.setOnDisconnectCallback {
            automationEngine.onAccessibilityDisconnected()
        }
    }

    fun currentDisplayBounds(): ScreenBounds = readWindowBounds(appContext)

    companion object {
        fun readWindowBounds(context: Context): ScreenBounds {
            val wm = context.getSystemService(Context.WINDOW_SERVICE) as? WindowManager
                ?: return ScreenBounds(1080, 2400)
            return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                val rect = wm.maximumWindowMetrics.bounds
                ScreenBounds(rect.width().coerceAtLeast(320), rect.height().coerceAtLeast(480))
            } else {
                val metrics = DisplayMetrics()
                @Suppress("DEPRECATION")
                wm.defaultDisplay.getRealMetrics(metrics)
                ScreenBounds(metrics.widthPixels.coerceAtLeast(320), metrics.heightPixels.coerceAtLeast(480))
            }
        }
    }
}

class AutoClickerApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }

    companion object {
        fun from(context: Context): AppContainer =
            (context.applicationContext as AutoClickerApp).container
    }
}
