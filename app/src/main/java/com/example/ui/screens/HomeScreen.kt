package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccessibilityNew
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.FiberManualRecord
import androidx.compose.material.icons.rounded.Gesture
import androidx.compose.material.icons.rounded.GpsFixed
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Hub
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.SwipeUp
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.model.AutomationMode
import com.example.model.EngineStatus
import com.example.model.PermissionState
import com.example.model.SessionRecord
import com.example.ui.MainUiState
import com.example.ui.components.AppLogoMark
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.GlassCard
import com.example.ui.components.GradientButton
import com.example.ui.components.NeonTag
import com.example.ui.components.PermissionStatusPill
import com.example.ui.components.SectionHeader
import com.example.ui.components.formatDuration
import com.example.ui.components.formatInterval
import com.example.ui.components.formatNumber
import com.example.ui.components.formatTimestamp
import com.example.ui.theme.AppTheme
import com.example.ui.theme.MonoMetricStyle
import com.example.ui.theme.MonoReadoutStyle

@Composable
fun HomeScreen(
    state: MainUiState,
    onOpenPermissions: () -> Unit,
    onQuickStart: () -> Unit,
    onCloseOverlay: () -> Unit,
    onTogglePause: () -> Unit,
    onStopEngine: () -> Unit,
    onOpenMode: (AutomationMode) -> Unit,
    onLaunchModeOverlay: (AutomationMode) -> Unit,
    onOpenRecorder: () -> Unit,
    onOpenHistory: () -> Unit,
    modifier: Modifier = Modifier
) {
    val ext = AppTheme.colors

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .widthIn(max = 840.dp),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Brand Header
        item(key = "header") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    AppLogoMark(size = 42.dp)
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Text(
                            text = "AUTO CLICKER PRO",
                            style = MaterialTheme.typography.titleLarge.copy(
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 1.1.sp
                            )
                        )
                        Text(
                            text = if (state.permissions.allRequiredGranted) "Engine ready" else "Setup required",
                            style = MaterialTheme.typography.bodySmall,
                            color = if (state.permissions.allRequiredGranted) ext.statusEnabled else ext.statusWarning
                        )
                    }
                }
                IconButton(
                    onClick = onOpenPermissions,
                    modifier = Modifier.testTag("home_permissions_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Security,
                        contentDescription = "Open permission setup",
                        tint = if (state.permissions.allRequiredGranted) ext.statusEnabled else ext.statusWarning
                    )
                }
            }
        }

        // Active automation live status bar
        item(key = "live_banner") {
            AnimatedVisibility(visible = state.engine.isActive || state.overlayVisible) {
                LiveSessionBanner(
                    state = state,
                    onTogglePause = onTogglePause,
                    onStop = onStopEngine,
                    onCloseOverlay = onCloseOverlay
                )
            }
        }

        // Hero Quick-Start Card with custom artwork
        item(key = "hero") {
            val singleInterval = formatInterval(state.clickData.singleConfig.intervalMs)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(24.dp))
                    .border(
                        1.2.dp,
                        Brush.linearGradient(listOf(ext.neonCyan.copy(alpha = 0.65f), ext.neonViolet.copy(alpha = 0.55f))),
                        RoundedCornerShape(24.dp)
                    )
            ) {
                Image(
                    painter = painterResource(id = R.drawable.img_dashboard_banner_1797577581590),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.matchParentSize()
                )
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .background(
                            Brush.horizontalGradient(
                                listOf(Color(0xEE050812), Color(0xCC080E1E), Color(0x44080E1E))
                            )
                        )
                )
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(20.dp)
                ) {
                    NeonTag(
                        text = if (state.overlayVisible) "OVERLAY ACTIVE" else "READY TO AUTOMATE",
                        tint = if (state.overlayVisible) ext.statusEnabled else ext.neonCyan
                    )
                    Spacer(Modifier.height(12.dp))
                    Text(
                        text = "Quick Start",
                        style = MaterialTheme.typography.headlineMedium,
                        color = Color.White
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "Launch floating ${state.activeOverlayMode.label.lowercase()} controls • Default $singleInterval",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color(0xFFD0DCF5)
                    )
                    Spacer(Modifier.height(16.dp))
                    GradientButton(
                        text = if (state.overlayVisible) "Switch / Show Panel" else "Quick Start Overlay",
                        icon = Icons.Rounded.Bolt,
                        testTag = "home_quick_start_button",
                        onClick = onQuickStart
                    )
                }
            }
        }

        // Permission Status Cards
        item(key = "permissions") {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                SectionHeader(
                    title = "System Permissions",
                    actionLabel = "Configure",
                    onAction = onOpenPermissions
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    PermissionMiniCard(
                        icon = Icons.Rounded.AccessibilityNew,
                        title = "Accessibility",
                        state = state.permissions.accessibility,
                        onClick = onOpenPermissions,
                        modifier = Modifier.weight(1f).testTag("perm_card_accessibility")
                    )
                    PermissionMiniCard(
                        icon = Icons.Rounded.Layers,
                        title = "Overlay",
                        state = state.permissions.overlay,
                        onClick = onOpenPermissions,
                        modifier = Modifier.weight(1f).testTag("perm_card_overlay")
                    )
                }
            }
        }

        // KPI Counters (Real persisted totals)
        item(key = "kpis") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                KpiCard(
                    icon = Icons.Rounded.TouchApp,
                    tint = ext.neonCyan,
                    label = "Total Clicks",
                    value = formatNumber(state.stats.totalActions + if (state.engine.isActive) state.engine.completedActions else 0),
                    modifier = Modifier.weight(1f)
                )
                KpiCard(
                    icon = Icons.Rounded.History,
                    tint = ext.neonViolet,
                    label = "Sessions",
                    value = formatNumber(state.stats.totalSessions),
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // 2x2 Automation Mode Grid
        item(key = "modes") {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                SectionHeader(title = "Automation Modes")
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    ModeTileCard(
                        icon = Icons.Rounded.GpsFixed,
                        tint = ext.neonCyan,
                        title = "Single Target",
                        subtitle = "${formatInterval(state.clickData.singleConfig.intervalMs)} • ${if (state.clickData.singleConfig.unlimited) "Loop" else "${state.clickData.singleConfig.clickLimit}x"}",
                        onClick = { onOpenMode(AutomationMode.SINGLE_TARGET) },
                        onLaunch = { onLaunchModeOverlay(AutomationMode.SINGLE_TARGET) },
                        modifier = Modifier.weight(1f).testTag("mode_card_single")
                    )
                    ModeTileCard(
                        icon = Icons.Rounded.Hub,
                        tint = ext.neonViolet,
                        title = "Multi Target",
                        subtitle = "${state.clickData.activeMultiProfile.targets.size} points • ${state.clickData.multiProfiles.size} profile${if (state.clickData.multiProfiles.size == 1) "" else "s"}",
                        onClick = { onOpenMode(AutomationMode.MULTI_TARGET) },
                        onLaunch = { onLaunchModeOverlay(AutomationMode.MULTI_TARGET) },
                        modifier = Modifier.weight(1f).testTag("mode_card_multi")
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    ModeTileCard(
                        icon = Icons.Rounded.SwipeUp,
                        tint = ext.statusEnabled,
                        title = "Auto Swipe",
                        subtitle = "${state.swipeData.activePreset.paths.size} path${if (state.swipeData.activePreset.paths.size == 1) "" else "s"} • ${state.swipeData.activePreset.name}",
                        onClick = { onOpenMode(AutomationMode.AUTO_SWIPE) },
                        onLaunch = { onLaunchModeOverlay(AutomationMode.AUTO_SWIPE) },
                        modifier = Modifier.weight(1f).testTag("mode_card_swipe")
                    )
                    ModeTileCard(
                        icon = Icons.Rounded.Gesture,
                        tint = ext.statusWarning,
                        title = "Gesture Recorder",
                        subtitle = "${state.recordings.size} saved recording${if (state.recordings.size == 1) "" else "s"}",
                        onClick = onOpenRecorder,
                        onLaunch = { onLaunchModeOverlay(AutomationMode.GESTURE_REPLAY) },
                        modifier = Modifier.weight(1f).testTag("mode_card_recorder")
                    )
                }
            }
        }

        // Recent Activity
        item(key = "recent_header") {
            SectionHeader(
                title = "Recent Activity",
                actionLabel = if (state.history.isNotEmpty()) "View All" else null,
                onAction = onOpenHistory
            )
        }

        if (state.history.isEmpty()) {
            item(key = "recent_empty") {
                EmptyStateCard(
                    icon = Icons.Rounded.History,
                    title = "No sessions recorded yet",
                    subtitle = "Start your first automation from the floating control panel to see real click counts and session durations here."
                )
            }
        } else {
            items(state.history.take(4), key = { it.id }) { record ->
                RecentSessionRow(record = record)
            }
        }

        item(key = "bottom_spacer") { Spacer(Modifier.height(12.dp)) }
    }
}

@Composable
private fun LiveSessionBanner(
    state: MainUiState,
    onTogglePause: () -> Unit,
    onStop: () -> Unit,
    onCloseOverlay: () -> Unit
) {
    val ext = AppTheme.colors
    val engine = state.engine
    val statusColor = when (engine.status) {
        EngineStatus.RUNNING -> ext.statusEnabled
        EngineStatus.PAUSED -> ext.statusWarning
        EngineStatus.COUNTDOWN -> ext.neonCyan
        else -> ext.neonViolet
    }
    GlassCard(accentBorder = true, strong = true) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                Icons.Rounded.FiberManualRecord,
                contentDescription = null,
                tint = statusColor,
                modifier = Modifier.size(12.dp)
            )
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = when (engine.status) {
                        EngineStatus.RUNNING -> "Running • ${engine.activeMode.label}"
                        EngineStatus.PAUSED -> "Paused • ${engine.activeMode.label}"
                        EngineStatus.COUNTDOWN -> "Starting in ${engine.countdownRemainingSec}s"
                        else -> "Floating Panel Active"
                    },
                    style = MaterialTheme.typography.titleMedium
                )
                Text(
                    text = if (engine.isActive) {
                        "${formatNumber(engine.completedActions)} actions • ${formatDuration(engine.elapsedMs)}"
                    } else {
                        "Mode: ${state.activeOverlayMode.label}"
                    },
                    style = MonoReadoutStyle,
                    color = ext.subtleText
                )
            }
            if (engine.status == EngineStatus.RUNNING || engine.status == EngineStatus.PAUSED) {
                IconButton(onClick = onTogglePause) {
                    Icon(
                        if (engine.status == EngineStatus.RUNNING) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = if (engine.status == EngineStatus.RUNNING) "Pause" else "Resume",
                        tint = ext.statusWarning
                    )
                }
                IconButton(onClick = onStop) {
                    Icon(Icons.Rounded.Stop, contentDescription = "Stop", tint = ext.statusError)
                }
            } else if (state.overlayVisible) {
                IconButton(onClick = onCloseOverlay) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close overlay", tint = ext.subtleText)
                }
            }
        }
    }
}

@Composable
private fun PermissionMiniCard(
    icon: ImageVector,
    title: String,
    state: PermissionState,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val ext = AppTheme.colors
    GlassCard(
        modifier = modifier,
        onClick = onClick,
        accentBorder = state != PermissionState.ENABLED,
        contentPadding = PaddingValues(14.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (state == PermissionState.ENABLED) ext.statusEnabled else ext.statusWarning,
            modifier = Modifier.size(22.dp)
        )
        Spacer(Modifier.height(8.dp))
        Text(title, style = MaterialTheme.typography.titleMedium, maxLines = 1)
        Spacer(Modifier.height(6.dp))
        PermissionStatusPill(state = state)
    }
}

@Composable
private fun KpiCard(
    icon: ImageVector,
    tint: Color,
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    val ext = AppTheme.colors
    GlassCard(modifier = modifier, contentPadding = PaddingValues(14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(tint.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(18.dp))
            }
            Spacer(Modifier.width(8.dp))
            Text(label, style = MaterialTheme.typography.labelMedium, color = ext.subtleText)
        }
        Spacer(Modifier.height(10.dp))
        Text(
            text = value,
            style = MonoMetricStyle,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun ModeTileCard(
    icon: ImageVector,
    tint: Color,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    onLaunch: () -> Unit,
    modifier: Modifier = Modifier
) {
    val ext = AppTheme.colors
    GlassCard(
        modifier = modifier,
        onClick = onClick,
        contentPadding = PaddingValues(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(RoundedCornerShape(13.dp))
                    .background(tint.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(22.dp))
            }
            IconButton(onClick = onLaunch) {
                Icon(
                    Icons.Rounded.PlayArrow,
                    contentDescription = "Launch $title overlay",
                    tint = tint,
                    modifier = Modifier.size(22.dp)
                )
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(title, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Spacer(Modifier.height(2.dp))
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodySmall,
            color = ext.subtleText,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun RecentSessionRow(
    record: SessionRecord,
    modifier: Modifier = Modifier
) {
    val ext = AppTheme.colors
    val (icon, tint) = when (record.mode) {
        AutomationMode.SINGLE_TARGET -> Icons.Rounded.GpsFixed to ext.neonCyan
        AutomationMode.MULTI_TARGET -> Icons.Rounded.Hub to ext.neonViolet
        AutomationMode.AUTO_SWIPE -> Icons.Rounded.SwipeUp to ext.statusEnabled
        AutomationMode.GESTURE_REPLAY -> Icons.Rounded.Gesture to ext.statusWarning
    }
    GlassCard(modifier = modifier.fillMaxWidth(), contentPadding = PaddingValues(14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(tint.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(20.dp))
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = record.profileName,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${record.mode.shortLabel} • ${record.outcome.label} • ${formatTimestamp(record.startedAtMs)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = ext.subtleText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(Modifier.width(8.dp))
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = "${formatNumber(record.actionCount)}",
                    style = MonoReadoutStyle.copy(fontWeight = FontWeight.Bold, color = tint)
                )
                Text(
                    text = formatDuration(record.durationMs),
                    style = MaterialTheme.typography.bodySmall,
                    color = ext.subtleText
                )
            }
        }
    }
}
