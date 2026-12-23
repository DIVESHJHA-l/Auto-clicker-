package com.example.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.History
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.HistoryStats
import com.example.model.AutomationMode
import com.example.model.SessionRecord
import com.example.ui.components.ConfirmActionDialog
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.GlassCard
import com.example.ui.components.formatDuration
import com.example.ui.components.formatNumber
import com.example.ui.theme.AppTheme
import com.example.ui.theme.MonoMetricStyle
import com.example.ui.theme.MonoReadoutStyle

@Composable
fun HistoryScreen(
    records: List<SessionRecord>,
    stats: HistoryStats,
    onDeleteRecord: (String) -> Unit,
    onClearAll: () -> Unit,
    modifier: Modifier = Modifier
) {
    val ext = AppTheme.colors
    var modeFilter by remember { mutableStateOf<AutomationMode?>(null) }
    var showClearDialog by remember { mutableStateOf(false) }

    val filtered = remember(records, modeFilter) {
        if (modeFilter == null) records else records.filter { it.mode == modeFilter }
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .widthIn(max = 840.dp),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text("History & Statistics", style = MaterialTheme.typography.headlineMedium)
                    Text(
                        "Recorded only from real automation runs",
                        style = MaterialTheme.typography.bodySmall,
                        color = ext.subtleText
                    )
                }
                if (records.isNotEmpty()) {
                    IconButton(onClick = { showClearDialog = true }) {
                        Icon(Icons.Rounded.DeleteSweep, contentDescription = "Clear all history", tint = ext.statusError)
                    }
                }
            }
        }

        // Summary metrics 2x2
        item {
            GlassCard(accentBorder = true) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    StatCell("Total Actions", formatNumber(stats.totalActions), ext.neonCyan, Modifier.weight(1f))
                    StatCell("Sessions", formatNumber(stats.totalSessions), ext.neonViolet, Modifier.weight(1f))
                }
                Spacer(Modifier.height(14.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    StatCell("Total Runtime", formatDuration(stats.totalDurationMs), ext.statusEnabled, Modifier.weight(1f))
                    StatCell("Avg Session", formatDuration(stats.averageDurationMs), ext.statusWarning, Modifier.weight(1f))
                }
            }
        }

        // Mode breakdown bar chart
        item {
            ModeBreakdownCard(stats = stats)
        }

        // Filter chips
        item {
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = modeFilter == null,
                    onClick = { modeFilter = null },
                    label = { Text("All (${records.size})") },
                    modifier = Modifier.heightIn(min = 48.dp)
                )
                AutomationMode.entries.forEach { mode ->
                    val count = records.count { it.mode == mode }
                    FilterChip(
                        selected = modeFilter == mode,
                        onClick = { modeFilter = mode },
                        label = { Text("${mode.shortLabel} ($count)") },
                        modifier = Modifier.heightIn(min = 48.dp)
                    )
                }
            }
        }

        if (filtered.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Rounded.History,
                    title = if (records.isEmpty()) "No history yet" else "No matching sessions",
                    subtitle = if (records.isEmpty()) {
                        "Every real click, swipe, or gesture session you run is logged here automatically with counts and duration."
                    } else {
                        "Try choosing a different automation mode filter."
                    }
                )
            }
        } else {
            items(filtered, key = { it.id }) { record ->
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                    RecentSessionRow(record = record, modifier = Modifier.weight(1f))
                    IconButton(onClick = { onDeleteRecord(record.id) }) {
                        Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete session", tint = ext.subtleText)
                    }
                }
            }
        }

        item { Spacer(Modifier.height(12.dp)) }
    }

    if (showClearDialog) {
        ConfirmActionDialog(
            title = "Clear Session History?",
            message = "This permanently removes all ${records.size} logged sessions and resets aggregate click totals.",
            confirmText = "Clear All",
            destructive = true,
            onDismiss = { showClearDialog = false },
            onConfirm = onClearAll
        )
    }
}

@Composable
private fun StatCell(
    label: String,
    value: String,
    tint: Color,
    modifier: Modifier = Modifier
) {
    val ext = AppTheme.colors
    Column(modifier = modifier) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = ext.subtleText)
        Spacer(Modifier.height(4.dp))
        Text(value, style = MonoMetricStyle.copy(color = tint))
    }
}

@Composable
private fun ModeBreakdownCard(stats: HistoryStats) {
    val ext = AppTheme.colors
    val modes = AutomationMode.entries
    val maxVal = (modes.maxOfOrNull { stats.actionsByMode[it] ?: 0L } ?: 0L).coerceAtLeast(1L)

    GlassCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.BarChart, contentDescription = null, tint = ext.neonCyan)
            Spacer(Modifier.width(8.dp))
            Text("Actions by Mode", style = MaterialTheme.typography.titleMedium)
        }
        Spacer(Modifier.height(14.dp))
        Canvas(modifier = Modifier.fillMaxWidth().height(120.dp)) {
            val count = modes.size
            val slotW = size.width / count
            val barW = (slotW * 0.48f).coerceAtMost(56.dp.toPx())
            val chartH = size.height - 8.dp.toPx()

            modes.forEachIndexed { idx, mode ->
                val v = stats.actionsByMode[mode] ?: 0L
                val frac = (v.toFloat() / maxVal.toFloat()).coerceIn(if (v > 0) 0.08f else 0.02f, 1f)
                val barH = chartH * frac
                val left = idx * slotW + (slotW - barW) / 2f
                val top = size.height - barH
                val barColor = when (mode) {
                    AutomationMode.SINGLE_TARGET -> ext.neonCyan
                    AutomationMode.MULTI_TARGET -> ext.neonViolet
                    AutomationMode.AUTO_SWIPE -> ext.statusEnabled
                    AutomationMode.GESTURE_REPLAY -> ext.statusWarning
                }
                drawRoundRect(
                    color = barColor.copy(alpha = 0.14f),
                    topLeft = Offset(left, 0f),
                    size = Size(barW, size.height),
                    cornerRadius = CornerRadius(10.dp.toPx())
                )
                drawRoundRect(
                    brush = Brush.verticalGradient(listOf(barColor, barColor.copy(alpha = 0.55f))),
                    topLeft = Offset(left, top),
                    size = Size(barW, barH),
                    cornerRadius = CornerRadius(10.dp.toPx())
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        Row(modifier = Modifier.fillMaxWidth()) {
            modes.forEach { mode ->
                val v = stats.actionsByMode[mode] ?: 0L
                Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(mode.shortLabel, style = MaterialTheme.typography.labelSmall, color = ext.subtleText)
                    Text(formatNumber(v), style = MonoReadoutStyle.copy(fontWeight = FontWeight.Bold))
                }
            }
        }
    }
}
