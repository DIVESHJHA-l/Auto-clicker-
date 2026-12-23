package com.example.ui.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccessibilityNew
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.PrivacyTip
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.model.PermissionState
import com.example.model.PermissionStatus
import com.example.service.PermissionHelper
import com.example.ui.components.GlassCard
import com.example.ui.components.GradientButton
import com.example.ui.components.PermissionStatusPill
import com.example.ui.theme.AppTheme

@Composable
fun PermissionWizardDialog(
    status: PermissionStatus,
    onRefresh: () -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val ext = AppTheme.colors
    val notifLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) {
        onRefresh()
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 24.dp),
            shape = RoundedCornerShape(26.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            tonalElevation = 8.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = stringResource(R.string.perm_wizard_title),
                        style = MaterialTheme.typography.headlineSmall
                    )
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close permission wizard")
                    }
                }

                // Prominent Accessibility disclosure banner
                GlassCard(accentBorder = true) {
                    Row(verticalAlignment = Alignment.Top) {
                        Icon(
                            Icons.Rounded.PrivacyTip,
                            contentDescription = null,
                            tint = ext.neonCyan,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(Modifier.width(10.dp))
                        Column {
                            Text(
                                text = stringResource(R.string.perm_disclosure_title),
                                style = MaterialTheme.typography.titleSmall
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = stringResource(R.string.perm_disclosure_body),
                                style = MaterialTheme.typography.bodySmall,
                                color = ext.subtleText
                            )
                        }
                    }
                }

                PermissionStepCard(
                    step = "1",
                    icon = Icons.Rounded.AccessibilityNew,
                    tint = ext.neonCyan,
                    title = stringResource(R.string.perm_accessibility_title),
                    description = stringResource(R.string.perm_accessibility_desc),
                    state = status.accessibility,
                    buttonLabel = if (status.accessibility == PermissionState.ENABLED) "Manage" else stringResource(R.string.perm_open_settings),
                    testTag = "perm_accessibility_btn",
                    onClick = { PermissionHelper.openAccessibilitySettings(context) }
                )

                PermissionStepCard(
                    step = "2",
                    icon = Icons.Rounded.Layers,
                    tint = ext.neonViolet,
                    title = stringResource(R.string.perm_overlay_title),
                    description = stringResource(R.string.perm_overlay_desc),
                    state = status.overlay,
                    buttonLabel = if (status.overlay == PermissionState.ENABLED) "Manage" else stringResource(R.string.perm_open_settings),
                    testTag = "perm_overlay_btn",
                    onClick = { PermissionHelper.openOverlaySettings(context) }
                )

                if (PermissionHelper.requiresNotificationRuntimePermission()) {
                    PermissionStepCard(
                        step = "3",
                        icon = Icons.Rounded.NotificationsActive,
                        tint = ext.statusEnabled,
                        title = stringResource(R.string.perm_notifications_title),
                        description = stringResource(R.string.perm_notifications_desc),
                        state = status.notifications,
                        buttonLabel = if (status.notifications == PermissionState.ENABLED) "Settings" else stringResource(R.string.perm_grant),
                        testTag = "perm_notifications_btn",
                        onClick = {
                            if (status.notifications == PermissionState.ENABLED) {
                                PermissionHelper.openAppNotificationSettings(context)
                            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            }
                        }
                    )
                }

                Spacer(Modifier.height(4.dp))
                if (status.allRequiredGranted) {
                    GradientButton(
                        text = "All Ready — Continue",
                        onClick = onDismiss,
                        modifier = Modifier.fillMaxWidth(),
                        testTag = "perm_done_btn"
                    )
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = onDismiss,
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                        ) {
                            Text("Later")
                        }
                        Button(
                            onClick = onRefresh,
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                        ) {
                            Text("Recheck")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PermissionStepCard(
    step: String,
    icon: ImageVector,
    tint: Color,
    title: String,
    description: String,
    state: PermissionState,
    buttonLabel: String,
    testTag: String,
    onClick: () -> Unit
) {
    val ext = AppTheme.colors
    GlassCard(modifier = Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(tint.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(21.dp))
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text("Step $step • $title", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(4.dp))
                PermissionStatusPill(state = state)
            }
        }
        Spacer(Modifier.height(10.dp))
        Text(description, style = MaterialTheme.typography.bodySmall, color = ext.subtleText)
        Spacer(Modifier.height(12.dp))
        if (state == PermissionState.ENABLED) {
            OutlinedButton(
                onClick = onClick,
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag(testTag)
            ) {
                Icon(Icons.Rounded.Settings, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(buttonLabel)
            }
        } else {
            Button(
                onClick = onClick,
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag(testTag)
            ) {
                Icon(Icons.Rounded.Settings, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(buttonLabel)
            }
        }
    }
}
