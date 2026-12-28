package com.xc3fff0e.xmanager.data.install

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ResolveInfo
import android.net.Uri
import android.os.Build
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.graphics.drawable.toBitmap
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** One third-party installer app found on the phone. */
data class InstallerApp(
    val packageName: String,
    val label: String,
    val icon: ImageBitmap?,
)

/**
 * Finds the installer apps the user already has, so Settings can offer them.
 *
 * Nothing is named in code: the list comes from the phone's own package
 * manager by asking which apps answer the "open an APK" and "install a
 * package" intents. Android 11+ hides other apps unless the manifest declares
 * those two intents in a `<queries>` block, which it does.
 */
@Singleton
class ExternalInstallers @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    suspend fun list(): List<InstallerApp> = withContext(Dispatchers.IO) {
        val pm = context.packageManager
        val found = LinkedHashMap<String, ResolveInfo>()

        // The modern way an installer advertises itself: a VIEW for an APK.
        runCatching {
            val view = Intent(Intent.ACTION_VIEW).setDataAndType(
                Uri.parse("content://com.xc3fff0e.xmanager.placeholder/base.apk"),
                APK_MIME,
            )
            query(pm, view).forEach { info ->
                info.activityInfo?.packageName?.let { found.putIfAbsent(it, info) }
            }
        }

        // The older, still widely used way: INSTALL_PACKAGE with a file URI.
        runCatching {
            val install = Intent(Intent.ACTION_INSTALL_PACKAGE).setData(
                Uri.parse("file:///sdcard/xmanager.apk"),
            )
            query(pm, install).forEach { info ->
                info.activityInfo?.packageName?.let { found.putIfAbsent(it, info) }
            }
        }

        found.remove(context.packageName)

        found.values.map { info ->
            val pkg = info.activityInfo.packageName
            InstallerApp(
                packageName = pkg,
                label = runCatching { info.loadLabel(pm).toString() }.getOrNull()
                    ?.takeIf { it.isNotBlank() } ?: pkg,
                icon = runCatching {
                    info.loadIcon(pm).toBitmap(96, 96).asImageBitmap()
                }.getOrNull(),
            )
        }.sortedBy { it.label.lowercase() }
    }

    /** True when [packageName] is still installed on the phone. */
    fun isInstalled(packageName: String): Boolean {
        if (packageName.isBlank()) return false
        val pm = context.packageManager
        return runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getPackageInfo(packageName, PackageManager.PackageInfoFlags.of(0))
            } else {
                @Suppress("DEPRECATION")
                pm.getPackageInfo(packageName, 0)
            }
        }.isSuccess
    }

    private fun query(pm: PackageManager, intent: Intent): List<ResolveInfo> =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.queryIntentActivities(intent, PackageManager.ResolveInfoFlags.of(0))
        } else {
            @Suppress("DEPRECATION")
            pm.queryIntentActivities(intent, 0)
        }

    private companion object {
        const val APK_MIME = "application/vnd.android.package-archive"
    }
}
