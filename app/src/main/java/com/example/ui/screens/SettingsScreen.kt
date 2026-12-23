package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PrivacyTip
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Upload
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.BuildConfig
import com.example.R
import com.example.model.AppSettings
import com.example.model.FloatingPanelSize
import com.example.model.ThemeMode
import com.example.ui.AutoClickerViewModel
import com.example.ui.components.ConfirmActionDialog
import com.example.ui.components.GlassCard
import com.example.ui.components.LabeledSliderRow
import com.example.ui.components.SectionHeader
import com.example.ui.components.formatInterval
import com.example.ui.theme.AppTheme
import com.example.ui.theme.MonoReadoutStyle
import kotlin.math.roundToInt

@Composable
fun SettingsScreen(
    settings: AppSettings,
    viewModel: AutoClickerViewModel,
    onOpenPermissions: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val ext = AppTheme.colors

    var showResetDialog by remember { mutableStateOf(false) }
    var showAboutDialog by remember { mutableStateOf(false) }
    var showPrivacyDialog by remember { mutableStateOf(false) }
    var showJsonDialog by remember { mutableStateOf(false) }

    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) viewModel.exportToUri(uri)
    }

    val importLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) viewModel.importFromUri(uri)
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .widthIn(max = 840.dp),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Text("Settings", style = MaterialTheme.typography.headlineMedium)
            Text(
                "Customize appearance, floating controls, defaults, and backups",
                style = MaterialTheme.typography.bodySmall,
                color = ext.subtleText
            )
        }

        // Theme & Appearance
        item {
            GlassCard {
                Text("Appearance", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(10.dp))
                val themes = ThemeMode.entries
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth().testTag("settings_theme_selector")) {
                    themes.forEachIndexed { idx, mode ->
                        SegmentedButton(
                            selected = settings.themeMode == mode,
                            onClick = { viewModel.updateSettings { it.copy(themeMode = mode) } },
                            shape = SegmentedButtonDefaults.itemShape(index = idx, count = themes.size),
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Text(mode.label)
                        }
                    }
                }
            }
        }

        // Feedback & Behavior
        item {
            GlassCard {
                Text("Feedback & Behavior", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(8.dp))
                SettingSwitchRow(
                    title = "Haptic Feedback",
                    subtitle = "Subtle vibration when starting, stopping, and tapping",
                    checked = settings.hapticFeedback,
                    testTag = "settings_haptic_switch",
                    onCheckedChange = { v -> viewModel.updateSettings { it.copy(hapticFeedback = v) } }
                )
                SettingSwitchRow(
                    title = "Sound Feedback",
                    subtitle = "Soft system click tone while automating (throttled)",
                    checked = settings.soundFeedback,
                    testTag = "settings_sound_switch",
                    onCheckedChange = { v -> viewModel.updateSettings { it.copy(soundFeedback = v) } }
                )
                SettingSwitchRow(
                    title = "Keep Screen On",
                    subtitle = "Prevent sleep while an automation session is running",
                    checked = settings.keepScreenOn,
                    onCheckedChange = { v -> viewModel.updateSettings { it.copy(keepScreenOn = v) } }
                )
            }
        }

        // Floating Panel Controls + Live Preview
        item {
            GlassCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Floating Control Panel", style = MaterialTheme.typography.titleMedium)
                    // Live mini preview pill
                    Row(
                        modifier = Modifier
                            .alpha(settings.panelOpacity)
                            .clip(RoundedCornerShape(16.dp))
                            .background(Color(0xFF0B1224))
                            .border(1.dp, ext.neonCyan.copy(alpha = 0.6f), RoundedCornerShape(16.dp))
                            .padding(
                                horizontal = (10f * settings.panelSize.scale).dp,
                                vertical = (6f * settings.panelSize.scale).dp
                            ),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            Icons.Rounded.PlayArrow,
                            contentDescription = "Panel preview",
                            tint = ext.neonCyan,
                            modifier = Modifier.size((16f * settings.panelSize.scale).dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text("42", style = MonoReadoutStyle.copy(color = Color.White, fontWeight = FontWeight.Bold))
                    }
                }
                Spacer(Modifier.height(10.dp))
                LabeledSliderRow(
                    label = "Panel Opacity",
                    valueText = "${(settings.panelOpacity * 100).roundToInt()}%",
                    value = settings.panelOpacity,
                    onValueChange = { v -> viewModel.updateSettings { it.copy(panelOpacity = v) } },
                    valueRange = 0.3f..1.0f
                )
                Spacer(Modifier.height(8.dp))
                Text("Panel Size", style = MaterialTheme.typography.titleSmall)
                Spacer(Modifier.height(8.dp))
                val sizes = FloatingPanelSize.entries
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    sizes.forEachIndexed { idx, size ->
                        SegmentedButton(
                            selected = settings.panelSize == size,
                            onClick = { viewModel.updateSettings { it.copy(panelSize = size) } },
                            shape = SegmentedButtonDefaults.itemShape(index = idx, count = sizes.size),
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Text(size.label)
                        }
                    }
                }
            }
        }

        // Default Timings
        item {
            GlassCard {
                Text("Default Timings", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(8.dp))
                LabeledSliderRow(
                    label = "Default Click Interval",
                    valueText = formatInterval(settings.defaultClickIntervalMs),
                    value = settings.defaultClickIntervalMs.coerceIn(20L, 3000L).toFloat(),
                    onValueChange = { v ->
                        viewModel.updateSettings { it.copy(defaultClickIntervalMs = (v / 10f).roundToInt() * 10L) }
                    },
                    valueRange = 20f..3000f
                )
                LabeledSliderRow(
                    label = "Default Click Duration",
                    valueText = "${settings.defaultClickDurationMs}ms",
                    value = settings.defaultClickDurationMs.coerceIn(20L, 500L).toFloat(),
                    onValueChange = { v ->
                        viewModel.updateSettings { it.copy(defaultClickDurationMs = (v / 10f).roundToInt() * 10L) }
                    },
                    valueRange = 20f..500f
                )
                LabeledSliderRow(
                    label = "Default Swipe Duration",
                    valueText = "${settings.defaultSwipeDurationMs}ms",
                    value = settings.defaultSwipeDurationMs.coerceIn(100L, 2000L).toFloat(),
                    onValueChange = { v ->
                        viewModel.updateSettings { it.copy(defaultSwipeDurationMs = (v / 20f).roundToInt() * 20L) }
                    },
                    valueRange = 100f..2000f
                )
            }
        }

        // Backup & Import/Export
        item {
            SectionHeader(title = "Profiles & Backup")
        }
        item {
            GlassCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = { exportLauncher.launch("auto_clicker_pro_backup.json") },
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                    ) {
                        Icon(Icons.Rounded.Upload, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Export File")
                    }
                    OutlinedButton(
                        onClick = { importLauncher.launch(arrayOf("application/json", "text/plain")) },
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                    ) {
                        Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Import File")
                    }
                }
                Spacer(Modifier.height(10.dp))
                OutlinedButton(
                    onClick = { showJsonDialog = true },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                ) {
                    Icon(Icons.Rounded.Code, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Copy / Paste JSON Backup")
                }
            }
        }

        // Permissions, Reset, About & Privacy
        item {
            GlassCard {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedButton(
                        onClick = onOpenPermissions,
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                    ) {
                        Icon(Icons.Rounded.Security, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Permission Setup Wizard")
                    }
                    OutlinedButton(
                        onClick = { showPrivacyDialog = true },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                    ) {
                        Icon(Icons.Rounded.PrivacyTip, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Privacy & Accessibility Info")
                    }
                    OutlinedButton(
                        onClick = { showAboutDialog = true },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                    ) {
                        Icon(Icons.Rounded.Info, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("About Auto Clicker Pro")
                    }
                    OutlinedButton(
                        onClick = { showResetDialog = true },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("settings_reset_button")
                    ) {
                        Icon(Icons.Rounded.RestartAlt, contentDescription = null, tint = ext.statusError, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Reset Settings to Defaults", color = ext.statusError)
                    }
                }
                Spacer(Modifier.height(14.dp))
                Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    Text(
                        text = "Auto Clicker Pro • Version ${BuildConfig.VERSION_NAME}",
                        style = MonoReadoutStyle,
                        color = ext.subtleText
                    )
                }
            }
        }

        item { Spacer(Modifier.height(12.dp)) }
    }

    if (showResetDialog) {
        ConfirmActionDialog(
            title = "Reset Settings?",
            message = "Restore theme, feedback, floating panel appearance, and default timings to factory values. Saved profiles and history will be kept.",
            confirmText = "Reset",
            destructive = true,
            onDismiss = { showResetDialog = false },
            onConfirm = viewModel::resetSettings
        )
    }

    if (showAboutDialog) {
        AlertDialog(
            onDismissRequest = { showAboutDialog = false },
            title = { Text("About Auto Clicker Pro") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(stringResource(R.string.about_body), style = MaterialTheme.typography.bodyMedium)
                    Text("Version: ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})", style = MonoReadoutStyle)
                }
            },
            confirmButton = { Button(onClick = { showAboutDialog = false }) { Text("Close") } }
        )
    }

    if (showPrivacyDialog) {
        AlertDialog(
            onDismissRequest = { showPrivacyDialog = false },
            title = { Text("Privacy & Accessibility") },
            text = { Text(stringResource(R.string.privacy_body), style = MaterialTheme.typography.bodyMedium) },
            confirmButton = { Button(onClick = { showPrivacyDialog = false }) { Text("Understood") } }
        )
    }

    if (showJsonDialog) {
        JsonBackupDialog(
            initialJson = remember { viewModel.buildExportJson() },
            onCopy = { text ->
                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                cm?.setPrimaryClip(ClipData.newPlainText("Auto Clicker Pro Backup", text))
            },
            onImport = { text ->
                viewModel.importFromJson(text)
                showJsonDialog = false
            },
            onDismiss = { showJsonDialog = false }
        )
    }
}

@Composable
private fun SettingSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String? = null
) {
    val ext = AppTheme.colors
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = ext.subtleText)
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = if (testTag != null) Modifier.testTag(testTag) else Modifier
        )
    }
}

@Composable
private fun JsonBackupDialog(
    initialJson: String,
    onCopy: (String) -> Unit,
    onImport: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var text by remember { mutableStateOf(initialJson) }
    var copied by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("JSON Configuration Backup") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    "Copy this JSON to back up your profiles and gestures, or paste a saved backup and tap Import.",
                    style = MaterialTheme.typography.bodySmall
                )
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    modifier = Modifier.fillMaxWidth().height(210.dp),
                    textStyle = MonoReadoutStyle
                )
                OutlinedButton(
                    onClick = {
                        onCopy(text)
                        copied = true
                    },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                ) {
                    Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(if (copied) "Copied to Clipboard" else "Copy JSON")
                }
            }
        },
        confirmButton = {
            Button(onClick = { onImport(text) }) { Text("Import") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        }
    )
}
