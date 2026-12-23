package com.example.ui.components

import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

fun formatNumber(value: Long): String = NumberFormat.getIntegerInstance(Locale.US).format(value)

fun formatNumber(value: Int): String = NumberFormat.getIntegerInstance(Locale.US).format(value)

fun formatInterval(ms: Long): String = when {
    ms >= 60_000L -> String.format(Locale.US, "%.1fm", ms / 60_000.0)
    ms >= 1_000L -> {
        val sec = ms / 1000.0
        if (ms % 1000L == 0L) "${ms / 1000L}s" else String.format(Locale.US, "%.2fs", sec)
    }
    else -> "${ms}ms"
}

fun formatDuration(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    val hrs = totalSec / 3600L
    val mins = (totalSec % 3600L) / 60L
    val secs = totalSec % 60L
    return when {
        hrs > 0 -> String.format(Locale.US, "%dh %02dm %02ds", hrs, mins, secs)
        mins > 0 -> String.format(Locale.US, "%dm %02ds", mins, secs)
        ms in 1L..999L -> "${ms}ms"
        else -> "${secs}s"
    }
}

fun formatTimestamp(ms: Long): String {
    val now = System.currentTimeMillis()
    val diff = (now - ms).coerceAtLeast(0L)
    return when {
        diff < 60_000L -> "Just now"
        diff < 3_600_000L -> "${diff / 60_000L}m ago"
        diff < 86_400_000L -> SimpleDateFormat("HH:mm", Locale.US).format(Date(ms))
        else -> SimpleDateFormat("MMM d, HH:mm", Locale.US).format(Date(ms))
    }
}
