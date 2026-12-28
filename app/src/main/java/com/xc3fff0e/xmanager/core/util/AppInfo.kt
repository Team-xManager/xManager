package com.xc3fff0e.xmanager.core.util

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.os.Build
import com.xc3fff0e.xmanager.BuildConfig

internal fun Context.findActivity(): Activity? {
    var current = this
    while (current is ContextWrapper) {
        if (current is Activity) return current
        current = current.baseContext
    }
    return null
}

internal fun appVersionName(context: Context): String = runCatching {
    context.packageManager.getPackageInfo(context.packageName, 0).versionName
}.getOrNull()?.takeIf { it.isNotBlank() } ?: BuildConfig.VERSION_NAME

internal fun appVersionCode(context: Context): Long = runCatching {
    val info = context.packageManager.getPackageInfo(context.packageName, 0)
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) info.longVersionCode
    else @Suppress("DEPRECATION") info.versionCode.toLong()
}.getOrNull() ?: BuildConfig.VERSION_CODE.toLong()

internal val USER_AGENT: String = "xManager/${BuildConfig.VERSION_NAME} (Android)"
