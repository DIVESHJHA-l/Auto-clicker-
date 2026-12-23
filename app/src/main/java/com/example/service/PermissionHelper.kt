package com.example.service

import android.Manifest
import android.accessibilityservice.AccessibilityServiceInfo
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.text.TextUtils
import android.view.accessibility.AccessibilityManager
import androidx.core.content.ContextCompat
import com.example.model.PermissionState
import com.example.model.PermissionStatus

object PermissionHelper {

    fun getStatus(context: Context): PermissionStatus {
        val accEnabled = isAccessibilityEnabled(context) || ServiceBridge.accessibilityConnected.value
        val overlayEnabled = canDrawOverlays(context)
        val notifEnabled = isNotificationGranted(context)
        return PermissionStatus(
            accessibility = if (accEnabled) PermissionState.ENABLED else PermissionState.ACTION_REQUIRED,
            overlay = if (overlayEnabled) PermissionState.ENABLED else PermissionState.ACTION_REQUIRED,
            notifications = if (notifEnabled) PermissionState.ENABLED else PermissionState.DISABLED
        )
    }

    fun isAccessibilityEnabled(context: Context): Boolean {
        val expectedComponent = ComponentName(context, AutoClickAccessibilityService::class.java)
        val expectedFlat = expectedComponent.flattenToString()
        val expectedShort = expectedComponent.flattenToShortString()

        val enabledSetting = runCatching {
            Settings.Secure.getString(
                context.contentResolver,
                Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
            )
        }.getOrNull()

        if (!enabledSetting.isNullOrBlank()) {
            val splitter = TextUtils.SimpleStringSplitter(':')
            splitter.setString(enabledSetting)
            while (splitter.hasNext()) {
                val entry = splitter.next()
                if (entry.equals(expectedFlat, ignoreCase = true) ||
                    entry.equals(expectedShort, ignoreCase = true)
                ) {
                    return true
                }
            }
        }

        val am = context.getSystemService(Context.ACCESSIBILITY_SERVICE) as? AccessibilityManager
        val running = runCatching {
            am?.getEnabledAccessibilityServiceList(AccessibilityServiceInfo.FEEDBACK_ALL_MASK)
        }.getOrNull().orEmpty()
        return running.any { info ->
            val svcInfo = info.resolveInfo?.serviceInfo ?: return@any false
            svcInfo.packageName == context.packageName &&
                svcInfo.name == AutoClickAccessibilityService::class.java.name
        }
    }

    fun canDrawOverlays(context: Context): Boolean = runCatching {
        Settings.canDrawOverlays(context)
    }.getOrDefault(false)

    fun isNotificationGranted(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    fun requiresNotificationRuntimePermission(): Boolean =
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU

    fun openAccessibilitySettings(context: Context) {
        val componentName = ComponentName(context, AutoClickAccessibilityService::class.java)
            .flattenToString()
        val intent = Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            val bundle = Bundle().apply {
                putString(":settings:fragment_args_key", componentName)
            }
            putExtra(":settings:fragment_args_key", componentName)
            putExtra(":settings:show_fragment_args", bundle)
        }
        runCatching { context.startActivity(intent) }.onFailure {
            runCatching {
                context.startActivity(
                    Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                )
            }
        }
    }

    fun openOverlaySettings(context: Context) {
        val intent = Intent(
            Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
            Uri.parse("package:${context.packageName}")
        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { context.startActivity(intent) }.onFailure {
            runCatching {
                context.startActivity(
                    Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                )
            }
        }
    }

    fun openAppNotificationSettings(context: Context) {
        val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
            putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(intent) }
    }
}
