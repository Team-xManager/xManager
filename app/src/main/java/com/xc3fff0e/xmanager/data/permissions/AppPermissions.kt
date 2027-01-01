package com.xc3fff0e.xmanager.data.permissions

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

enum class AppPermission {
    INSTALL_APPS,

    BATTERY_UNRESTRICTED,

    NOTIFICATIONS,
}

@Singleton
class AppPermissions @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    fun isGranted(permission: AppPermission): Boolean = when (permission) {
        AppPermission.INSTALL_APPS -> canInstallPackages()
        AppPermission.BATTERY_UNRESTRICTED -> isBatteryUnrestricted()
        AppPermission.NOTIFICATIONS -> canPostNotifications()
    }

    fun missing(): List<AppPermission> = AppPermission.entries.filterNot(::isGranted)

    fun canInstallPackages(): Boolean = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        runCatching { context.packageManager.canRequestPackageInstalls() }.getOrDefault(false)
    } else {
        true
    }

    fun isBatteryUnrestricted(): Boolean = runCatching {
        val pm = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
        pm?.isIgnoringBatteryOptimizations(context.packageName) == true
    }.getOrDefault(false)

    fun canPostNotifications(): Boolean = runCatching {
        val enabled = NotificationManagerCompat.from(context).areNotificationsEnabled()
        if (!enabled) return@runCatching false
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }.getOrDefault(false)

    fun needsRuntimeRequest(permission: AppPermission): Boolean =
        permission == AppPermission.NOTIFICATIONS &&
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU

    fun openSettings(permission: AppPermission): Boolean {
        val intent = when (permission) {
            AppPermission.INSTALL_APPS -> installSettingsIntent()
            AppPermission.BATTERY_UNRESTRICTED ->
                Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)
            AppPermission.NOTIFICATIONS -> notificationSettingsIntent()
        }
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return runCatching { context.startActivity(intent) }.isSuccess
    }

    private fun installSettingsIntent(): Intent =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:${context.packageName}"),
            )
        } else {
            Intent(
                Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                Uri.parse("package:${context.packageName}"),
            )
        }

    private fun notificationSettingsIntent(): Intent =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
        } else {
            Intent(
                Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                Uri.parse("package:${context.packageName}"),
            )
        }
}
