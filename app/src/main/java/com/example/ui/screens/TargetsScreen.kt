package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.GpsFixed
import androidx.compose.material.icons.rounded.Hub
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SwipeUp
import androidx.compose.material3.AssistChip
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.SwipeDirection
import com.example.model.AutomationMode
import com.example.model.ClickTarget
import com.example.model.MultiTargetProfile
import com.example.model.SingleTargetConfig
import com.example.model.SwipePath
import com.example.model.SwipePreset
import com.example.ui.AutoClickerViewModel
import com.example.ui.MainUiState
import com.example.ui.components.AdvancedTimingCard
import com.example.ui.components.ConfirmActionDialog
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.GlassCard
import com.example.ui.components.GradientButton
import com.example.ui.components.LabeledSliderRow
import com.example.ui.components.NeonTag
import com.example.ui.components.NumericStepperRow
import com.example.ui.components.SectionHeader
import com.example.ui.components.TextInputDialog
import com.example.ui.components.formatInterval
import com.example.ui.theme.AppTheme
import com.example.ui.theme.MonoReadoutStyle
import kotlin.math.roundToInt

@Composable
fun TargetsScreen(
    state: MainUiState,
    selectedMode: AutomationMode,
    viewModel: AutoClickerViewModel,
    modifier: Modifier = Modifier
) {
    val modes = listOf(AutomationMode.SINGLE_TARGET, AutomationMode.MULTI_TARGET, AutomationMode.AUTO_SWIPE)
    val effectiveMode = if (selectedMode in modes) selectedMode else AutomationMode.SINGLE_TARGET

    var editingTarget by remember { mutableStateOf<ClickTarget?>(null) }
    var editingSwipe by remember { mutableStateOf<SwipePath?>(null) }
    var showNewProfileDialog by remember { mutableStateOf(false) }
    var showRenameProfileDialog by remember { mutableStateOf(false) }
    var showDeleteProfileDialog by remember { mutableStateOf(false) }
    var showNewPresetDialog by remember { mutableStateOf(false) }
    var showRenamePresetDialog by remember { mutableStateOf(false) }
    var showDeletePresetDialog by remember { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .widthIn(max = 840.dp)
            .padding(horizontal = 16.dp)
    ) {
        Spacer(Modifier.height(14.dp))
        Text("Targets & Swipes", style = MaterialTheme.typography.headlineMedium)
        Spacer(Modifier.height(12.dp))

        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth().testTag("targets_mode_switcher")) {
            modes.forEachIndexed { idx, mode ->
                SegmentedButton(
                    selected = effectiveMode == mode,
                    onClick = { viewModel.setTargetTabMode(mode) },
                    shape = SegmentedButtonDefaults.itemShape(index = idx, count = modes.size),
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text(mode.shortLabel, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
        Spacer(Modifier.height(12.dp))

        when (effectiveMode) {
            AutomationMode.SINGLE_TARGET -> SingleTargetPane(
                config = state.clickData.singleConfig,
                onUpdate = viewModel::updateSingleConfig,
                onReset = viewModel::resetSingleConfig,
                onLaunch = { viewModel.launchOverlay(AutomationMode.SINGLE_TARGET) }
            )
            AutomationMode.MULTI_TARGET -> MultiTargetPane(
                profiles = state.clickData.multiProfiles,
                activeProfile = state.clickData.activeMultiProfile,
                onSelectProfile = viewModel::selectMultiProfile,
                onNewProfile = { showNewProfileDialog = true },
                onRenameProfile = { showRenameProfileDialog = true },
                onDuplicateProfile = { viewModel.duplicateMultiProfile(state.clickData.activeMultiProfile.id) },
                onDeleteProfile = { showDeleteProfileDialog = true },
                onUpdateProfile = viewModel::updateActiveMultiProfile,
                onAddTarget = viewModel::addTarget,
                onEditTarget = { editingTarget = it },
                onToggleTarget = { id, en -> viewModel.updateTarget(id) { it.copy(enabled = en) } },
                onMoveTarget = viewModel::moveTarget,
                onDeleteTarget = viewModel::removeTarget,
                onLaunch = { viewModel.launchOverlay(AutomationMode.MULTI_TARGET) }
            )
            else -> AutoSwipePane(
                presets = state.swipeData.presets,
                activePreset = state.swipeData.activePreset,
                onSelectPreset = viewModel::selectSwipePreset,
                onNewPreset = { showNewPresetDialog = true },
                onRenamePreset = { showRenamePresetDialog = true },
                onDeletePreset = { showDeletePresetDialog = true },
                onUpdatePreset = viewModel::updateActiveSwipePreset,
                onAddTemplate = viewModel::addSwipeTemplate,
                onAddPath = viewModel::addSwipePath,
                onEditPath = { editingSwipe = it },
                onTogglePath = { id, en -> viewModel.updateSwipePath(id) { it.copy(enabled = en) } },
                onMovePath = viewModel::moveSwipePath,
                onDeletePath = viewModel::removeSwipePath,
                onLaunch = { viewModel.launchOverlay(AutomationMode.AUTO_SWIPE) }
            )
        }
    }

    editingTarget?.let { target ->
        EditClickTargetDialog(
            target = target,
            onDismiss = { editingTarget = null },
            onSave = { updated -> viewModel.updateTarget(updated.id) { updated } }
        )
    }

    editingSwipe?.let { path ->
        EditSwipePathDialog(
            path = path,
            onDismiss = { editingSwipe = null },
            onSave = { updated -> viewModel.updateSwipePath(updated.id) { updated } }
        )
    }

    if (showNewProfileDialog) {
        TextInputDialog(
            title = "New Multi-Target Profile",
            label = "Profile name",
            initialValue = "",
            confirmText = "Create",
            onDismiss = { showNewProfileDialog = false },
            onConfirm = {
                viewModel.createMultiProfile(it)
                showNewProfileDialog = false
            }
        )
    }
    if (showRenameProfileDialog) {
        val active = state.clickData.activeMultiProfile
        TextInputDialog(
            title = "Rename Profile",
            label = "Profile name",
            initialValue = active.name,
            confirmText = "Rename",
            onDismiss = { showRenameProfileDialog = false },
            onConfirm = {
                viewModel.renameMultiProfile(active.id, it)
                showRenameProfileDialog = false
            }
        )
    }
    if (showDeleteProfileDialog) {
        val active = state.clickData.activeMultiProfile
        ConfirmActionDialog(
            title = "Delete Profile?",
            message = "Remove \"${active.name}\" and all ${active.targets.size} of its targets?",
            confirmText = "Delete",
            destructive = true,
            onDismiss = { showDeleteProfileDialog = false },
            onConfirm = { viewModel.deleteMultiProfile(active.id) }
        )
    }
    if (showNewPresetDialog) {
        TextInputDialog(
            title = "New Swipe Preset",
            label = "Preset name",
            initialValue = "",
            confirmText = "Create",
            onDismiss = { showNewPresetDialog = false },
            onConfirm = {
                viewModel.createSwipePreset(it)
                showNewPresetDialog = false
            }
        )
    }
    if (showRenamePresetDialog) {
        val active = state.swipeData.activePreset
        TextInputDialog(
            title = "Rename Swipe Preset",
            label = "Preset name",
            initialValue = active.name,
            confirmText = "Rename",
            onDismiss = { showRenamePresetDialog = false },
            onConfirm = {
                viewModel.renameSwipePreset(active.id, it)
                showRenamePresetDialog = false
            }
        )
    }
    if (showDeletePresetDialog) {
        val active = state.swipeData.activePreset
        ConfirmActionDialog(
            title = "Delete Swipe Preset?",
            message = "Remove \"${active.name}\" and its swipe paths?",
            confirmText = "Delete",
            destructive = true,
            onDismiss = { showDeletePresetDialog = false },
            onConfirm = { viewModel.deleteSwipePreset(active.id) }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SingleTargetPane(
    config: SingleTargetConfig,
    onUpdate: ((SingleTargetConfig) -> SingleTargetConfig) -> Unit,
    onReset: () -> Unit,
    onLaunch: () -> Unit
) {
    val ext = AppTheme.colors
    var limitInput by remember(config.clickLimit) { mutableStateOf(config.clickLimit.toString()) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            GradientButton(
                text = "Launch Single Target Overlay",
                icon = Icons.Rounded.GpsFixed,
                testTag = "single_launch_button",
                onClick = onLaunch
            )
        }
        item {
            GlassCard(accentBorder = true) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text("Saved Target Position", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "Drag the crosshair freely once launched",
                            style = MaterialTheme.typography.bodySmall,
                            color = ext.subtleText
                        )
                    }
                    NeonTag(
                        text = "${config.x.roundToInt()}, ${config.y.roundToInt()}",
                        tint = ext.neonCyan
                    )
                }
            }
        }
        item {
            GlassCard {
                LabeledSliderRow(
                    label = "Click Interval",
                    subtitle = "Delay between consecutive taps",
                    valueText = formatInterval(config.intervalMs),
                    value = config.intervalMs.coerceIn(20L, 5000L).toFloat(),
                    onValueChange = { raw ->
                        val snapped = (raw / 10f).roundToInt() * 10L
                        onUpdate { it.copy(intervalMs = snapped.coerceAtLeast(10L)) }
                    },
                    valueRange = 20f..5000f
                )
                Spacer(Modifier.height(6.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(50L, 100L, 250L, 500L, 1000L, 2000L).forEach { preset ->
                        FilterChip(
                            selected = config.intervalMs == preset,
                            onClick = { onUpdate { it.copy(intervalMs = preset) } },
                            label = { Text(formatInterval(preset)) },
                            modifier = Modifier.heightIn(min = 48.dp)
                        )
                    }
                }
                Spacer(Modifier.height(14.dp))
                LabeledSliderRow(
                    label = "Click Hold Duration",
                    subtitle = "How long each finger press stays down",
                    valueText = "${config.clickDurationMs}ms",
                    value = config.clickDurationMs.coerceIn(20L, 1000L).toFloat(),
                    onValueChange = { raw ->
                        onUpdate { it.copy(clickDurationMs = (raw / 10f).roundToInt() * 10L) }
                    },
                    valueRange = 20f..1000f
                )
            }
        }
        item {
            GlassCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Unlimited Clicks", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "Keep clicking until stopped or timer expires",
                            style = MaterialTheme.typography.bodySmall,
                            color = ext.subtleText
                        )
                    }
                    Switch(
                        checked = config.unlimited,
                        onCheckedChange = { u -> onUpdate { it.copy(unlimited = u) } }
                    )
                }
                if (!config.unlimited) {
                    Spacer(Modifier.height(12.dp))
                    OutlinedTextField(
                        value = limitInput,
                        onValueChange = { text ->
                            val clean = text.filter(Char::isDigit).take(7)
                            limitInput = clean
                            clean.toIntOrNull()?.takeIf { it > 0 }?.let { v ->
                                onUpdate { it.copy(clickLimit = v) }
                            }
                        },
                        label = { Text("Custom Click Limit") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
        item {
            AdvancedTimingCard(
                timing = config.timing,
                onTimingChange = { t -> onUpdate { it.copy(timing = t) } }
            )
        }
        item {
            OutlinedButton(
                onClick = onReset,
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
            ) {
                Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Reset Single Target Defaults")
            }
        }
    }
}

@Composable
private fun MultiTargetPane(
    profiles: List<MultiTargetProfile>,
    activeProfile: MultiTargetProfile,
    onSelectProfile: (String) -> Unit,
    onNewProfile: () -> Unit,
    onRenameProfile: () -> Unit,
    onDuplicateProfile: () -> Unit,
    onDeleteProfile: () -> Unit,
    onUpdateProfile: ((MultiTargetProfile) -> MultiTargetProfile) -> Unit,
    onAddTarget: () -> Unit,
    onEditTarget: (ClickTarget) -> Unit,
    onToggleTarget: (String, Boolean) -> Unit,
    onMoveTarget: (String, Int) -> Unit,
    onDeleteTarget: (String) -> Unit,
    onLaunch: () -> Unit
) {
    val ext = AppTheme.colors
    val enabledCount = activeProfile.targets.count { it.enabled }
    val sequenceText = if (enabledCount == 0) {
        "No active targets"
    } else {
        activeProfile.targets
            .mapIndexedNotNull { idx, t -> if (t.enabled) "T${idx + 1}" else null }
            .joinToString(" → ") + if (activeProfile.repeatForever) " → Repeat" else " (${activeProfile.repeatCount}×)"
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            GradientButton(
                text = "Launch Multi-Target Overlay",
                icon = Icons.Rounded.PlayArrow,
                testTag = "multi_launch_button",
                onClick = onLaunch
            )
        }
        item {
            GlassCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Saved Profiles", style = MaterialTheme.typography.titleMedium)
                    Row {
                        IconButton(onClick = onNewProfile) {
                            Icon(Icons.Rounded.Add, contentDescription = "Create profile")
                        }
                        IconButton(onClick = onRenameProfile) {
                            Icon(Icons.Rounded.Edit, contentDescription = "Rename profile")
                        }
                        IconButton(onClick = onDuplicateProfile) {
                            Icon(Icons.Rounded.ContentCopy, contentDescription = "Duplicate profile")
                        }
                        if (profiles.size > 1) {
                            IconButton(onClick = onDeleteProfile) {
                                Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete profile", tint = ext.statusError)
                            }
                        }
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    profiles.forEach { profile ->
                        FilterChip(
                            selected = profile.id == activeProfile.id,
                            onClick = { onSelectProfile(profile.id) },
                            label = { Text(profile.name, maxLines = 1) },
                            modifier = Modifier.heightIn(min = 48.dp)
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    text = sequenceText,
                    style = MonoReadoutStyle.copy(color = ext.neonCyan),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        item {
            SectionHeader(
                title = "Target Queue ($enabledCount/${activeProfile.targets.size})",
                actionLabel = "+ Add Point",
                onAction = onAddTarget
            )
        }
        if (activeProfile.targets.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Rounded.Hub,
                    title = "No targets in this sequence",
                    subtitle = "Add numbered click points here or directly from the floating control panel.",
                    actionLabel = "Add First Target",
                    onAction = onAddTarget
                )
            }
        } else {
            itemsIndexed(activeProfile.targets, key = { _, t -> t.id }) { idx, target ->
                GlassCard(contentPadding = PaddingValues(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(
                                    if (target.enabled) ext.neonViolet.copy(alpha = 0.24f)
                                    else MaterialTheme.colorScheme.surfaceVariant
                                )
                                .border(
                                    1.2.dp,
                                    if (target.enabled) ext.neonCyan else ext.glassBorder,
                                    CircleShape
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "${idx + 1}",
                                style = MonoReadoutStyle.copy(
                                    fontWeight = FontWeight.Bold,
                                    color = if (target.enabled) ext.neonCyan else ext.subtleText
                                )
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(target.label, style = MaterialTheme.typography.titleMedium, maxLines = 1)
                            Text(
                                text = "(${target.x.roundToInt()}, ${target.y.roundToInt()}) • ${formatInterval(target.intervalMs)} • hold ${target.clickDurationMs}ms",
                                style = MonoReadoutStyle,
                                color = ext.subtleText,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Switch(
                            checked = target.enabled,
                            onCheckedChange = { onToggleTarget(target.id, it) }
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End
                    ) {
                        IconButton(
                            onClick = { onMoveTarget(target.id, -1) },
                            enabled = idx > 0
                        ) {
                            Icon(Icons.Rounded.ArrowUpward, contentDescription = "Move up")
                        }
                        IconButton(
                            onClick = { onMoveTarget(target.id, 1) },
                            enabled = idx < activeProfile.targets.lastIndex
                        ) {
                            Icon(Icons.Rounded.ArrowDownward, contentDescription = "Move down")
                        }
                        IconButton(onClick = { onEditTarget(target) }) {
                            Icon(Icons.Rounded.Edit, contentDescription = "Edit target")
                        }
                        IconButton(onClick = { onDeleteTarget(target.id) }) {
                            Icon(Icons.Rounded.DeleteOutline, contentDescription = "Remove target", tint = ext.statusError)
                        }
                    }
                }
            }
        }
        item {
            GlassCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Repeat All Targets Indefinitely", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                    Switch(
                        checked = activeProfile.repeatForever,
                        onCheckedChange = { r -> onUpdateProfile { it.copy(repeatForever = r) } }
                    )
                }
                if (!activeProfile.repeatForever) {
                    Spacer(Modifier.height(8.dp))
                    NumericStepperRow(
                        label = "Repeat Cycles",
                        value = activeProfile.repeatCount,
                        onValueChange = { c -> onUpdateProfile { it.copy(repeatCount = c) } },
                        range = 1..5000
                    )
                }
            }
        }
        item {
            AdvancedTimingCard(
                timing = activeProfile.timing,
                onTimingChange = { t -> onUpdateProfile { it.copy(timing = t) } }
            )
        }
    }
}

@Composable
private fun AutoSwipePane(
    presets: List<SwipePreset>,
    activePreset: SwipePreset,
    onSelectPreset: (String) -> Unit,
    onNewPreset: () -> Unit,
    onRenamePreset: () -> Unit,
    onDeletePreset: () -> Unit,
    onUpdatePreset: ((SwipePreset) -> SwipePreset) -> Unit,
    onAddTemplate: (SwipeDirection) -> Unit,
    onAddPath: () -> Unit,
    onEditPath: (SwipePath) -> Unit,
    onTogglePath: (String, Boolean) -> Unit,
    onMovePath: (String, Int) -> Unit,
    onDeletePath: (String) -> Unit,
    onLaunch: () -> Unit
) {
    val ext = AppTheme.colors
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            GradientButton(
                text = "Launch Auto Swipe Overlay",
                icon = Icons.Rounded.SwipeUp,
                testTag = "swipe_launch_button",
                onClick = onLaunch
            )
        }
        item {
            GlassCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Swipe Presets", style = MaterialTheme.typography.titleMedium)
                    Row {
                        IconButton(onClick = onNewPreset) { Icon(Icons.Rounded.Add, contentDescription = "New preset") }
                        IconButton(onClick = onRenamePreset) { Icon(Icons.Rounded.Edit, contentDescription = "Rename preset") }
                        if (presets.size > 1) {
                            IconButton(onClick = onDeletePreset) {
                                Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete preset", tint = ext.statusError)
                            }
                        }
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    presets.forEach { preset ->
                        FilterChip(
                            selected = preset.id == activePreset.id,
                            onClick = { onSelectPreset(preset.id) },
                            label = { Text(preset.name, maxLines = 1) },
                            modifier = Modifier.heightIn(min = 48.dp)
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
                Text("Quick Direction Templates", style = MaterialTheme.typography.labelMedium, color = ext.subtleText)
                Spacer(Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SwipeDirection.entries.forEach { dir ->
                        AssistChip(
                            onClick = { onAddTemplate(dir) },
                            label = { Text("+ ${dir.label}") },
                            modifier = Modifier.heightIn(min = 48.dp)
                        )
                    }
                }
            }
        }
        item {
            SectionHeader(
                title = "Swipe Paths (${activePreset.paths.size})",
                actionLabel = "+ Custom",
                onAction = onAddPath
            )
        }
        if (activePreset.paths.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Rounded.SwipeUp,
                    title = "No swipe paths yet",
                    subtitle = "Pick a quick direction template above or add a custom draggable swipe vector.",
                    actionLabel = "Add Swipe Path",
                    onAction = onAddPath
                )
            }
        } else {
            itemsIndexed(activePreset.paths, key = { _, p -> p.id }) { idx, sp ->
                GlassCard(contentPadding = PaddingValues(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(ext.statusEnabled.copy(alpha = 0.16f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                "S${idx + 1}",
                                style = MonoReadoutStyle.copy(color = ext.statusEnabled, fontWeight = FontWeight.Bold)
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(sp.label, style = MaterialTheme.typography.titleMedium, maxLines = 1)
                            Text(
                                text = "(${sp.startX.roundToInt()},${sp.startY.roundToInt()}) → (${sp.endX.roundToInt()},${sp.endY.roundToInt()})",
                                style = MonoReadoutStyle,
                                color = ext.subtleText,
                                maxLines = 1
                            )
                            Text(
                                text = "Swipe ${sp.durationMs}ms • Wait ${formatInterval(sp.delayAfterMs)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = ext.neonCyan
                            )
                        }
                        Switch(checked = sp.enabled, onCheckedChange = { onTogglePath(sp.id, it) })
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        IconButton(onClick = { onMovePath(sp.id, -1) }, enabled = idx > 0) {
                            Icon(Icons.Rounded.ArrowUpward, contentDescription = "Move up")
                        }
                        IconButton(onClick = { onMovePath(sp.id, 1) }, enabled = idx < activePreset.paths.lastIndex) {
                            Icon(Icons.Rounded.ArrowDownward, contentDescription = "Move down")
                        }
                        IconButton(onClick = { onEditPath(sp) }) {
                            Icon(Icons.Rounded.Edit, contentDescription = "Edit swipe path")
                        }
                        IconButton(onClick = { onDeletePath(sp.id) }) {
                            Icon(Icons.Rounded.DeleteOutline, contentDescription = "Remove swipe path", tint = ext.statusError)
                        }
                    }
                }
            }
        }
        item {
            GlassCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Repeat Indefinitely", style = MaterialTheme.typography.titleMedium)
                    Switch(
                        checked = activePreset.repeatForever,
                        onCheckedChange = { r -> onUpdatePreset { it.copy(repeatForever = r) } }
                    )
                }
                if (!activePreset.repeatForever) {
                    Spacer(Modifier.height(8.dp))
                    NumericStepperRow(
                        label = "Repeat Count",
                        value = activePreset.repeatCount,
                        onValueChange = { c -> onUpdatePreset { it.copy(repeatCount = c) } },
                        range = 1..5000
                    )
                }
            }
        }
        item {
            AdvancedTimingCard(
                timing = activePreset.timing,
                onTimingChange = { t -> onUpdatePreset { it.copy(timing = t) } }
            )
        }
    }
}
