package com.xc3fff0e.xmanager.core.util

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.os.Build
import com.xc3fff0e.xmanager.BuildConfig

/**
 * Walks the context wrapper chain to find the hosting activity. Compose hands
 * screens a themed context, so the activity is never the context directly.
 */
internal fun Context.findActivity(): Activity? {
    var current = this
    while (current is ContextWrapper) {
        if (current is Activity) return current
        current = current.baseContext
    }
    return null
}

/** Installed version name, falling back to the build's own value. */
internal fun appVersionName(context: Context): String = runCatching {
    context.packageManager.getPackageInfo(context.packageName, 0).versionName
}.getOrNull()?.takeIf { it.isNotBlank() } ?: BuildConfig.VERSION_NAME

/** Installed version code, falling back to the build's own value. */
internal fun appVersionCode(context: Context): Long = runCatching {
    val info = context.packageManager.getPackageInfo(context.packageName, 0)
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) info.longVersionCode
    else @Suppress("DEPRECATION") info.versionCode.toLong()
}.getOrNull() ?: BuildConfig.VERSION_CODE.toLong()

/**
 * One User-Agent for every outbound request, built from the real version name
 * so it can never drift from what is installed.
 */
internal val USER_AGENT: String = "xManager/${BuildConfig.VERSION_NAME} (Android)"
