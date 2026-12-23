package com.example.engine

import android.content.Context
import android.media.AudioManager
import android.media.ToneGenerator
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import com.example.model.AppSettings

class AndroidFeedbackPlayer(
    context: Context,
    private val settingsProvider: () -> AppSettings
) : FeedbackPlayer {

    private val appContext = context.applicationContext
    private val vibrator: Vibrator? by lazy {
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val manager = appContext.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
                manager?.defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                appContext.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            }
        }.getOrNull()
    }

    @Volatile
    private var lastFeedbackAtMs = 0L

    override fun onActionDispatched() {
        val now = System.currentTimeMillis()
        // Throttle rapid clicks so vibration/audio never floods the system at high frequencies
        if (now - lastFeedbackAtMs < 65L) return
        lastFeedbackAtMs = now
        val s = settingsProvider()
        if (s.hapticFeedback) vibrate(12L, 90)
        if (s.soundFeedback) playTone(ToneGenerator.TONE_PROP_BEEP, 22)
    }

    override fun onSessionStarted() {
        val s = settingsProvider()
        if (s.hapticFeedback) vibrate(30L, 170)
        if (s.soundFeedback) playTone(ToneGenerator.TONE_PROP_ACK, 55)
    }

    override fun onSessionStopped() {
        val s = settingsProvider()
        if (s.hapticFeedback) vibrate(42L, 190)
        if (s.soundFeedback) playTone(ToneGenerator.TONE_PROP_NACK, 65)
    }

    private fun vibrate(durationMs: Long, amplitude: Int) {
        val vib = vibrator ?: return
        runCatching {
            if (!vib.hasVibrator()) return
            val effect = VibrationEffect.createOneShot(durationMs, amplitude.coerceIn(1, 255))
            vib.vibrate(effect)
        }
    }

    private fun playTone(toneType: Int, durationMs: Int) {
        runCatching {
            val tg = ToneGenerator(AudioManager.STREAM_SYSTEM, 42)
            tg.startTone(toneType, durationMs)
            // Release shortly after tone ends via lightweight post-delay thread
            android.os.Handler(android.os.Looper.getMainLooper()).postDelayed(
                { runCatching { tg.release() } },
                (durationMs + 40L)
            )
        }
    }
}
