package com.xc3fff0e.xmanager.data.install

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageInstaller
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import com.xc3fff0e.xmanager.data.settings.InstallMode
import com.xc3fff0e.xmanager.data.settings.SettingsRepository
import com.xc3fff0e.xmanager.domain.model.DownloadTask
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import java.security.MessageDigest
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable

enum class Ownership {
    NOT_INSTALLED,

    OURS,

    FOREIGN,
}

@Serializable
sealed interface InstallState {
    data object Idle : InstallState

    data object Checking : InstallState

    data object Installing : InstallState

    data class Installed(val owned: Boolean = false) : InstallState

    data object NeedsPermission : InstallState

    data class HandedOff(val installerLabel: String) : InstallState

    data object AskingInstall : InstallState

    data class Blocked(val reason: String) : InstallState

    data class Failed(val reason: String) : InstallState
}

data class ApkFacts(
    val packageName: String,
    val versionCode: Long,
    val versionName: String,
    val signers: Set<String>,
    val abis: List<String>,
)

data class InstalledFacts(
    val packageName: String,
    val versionCode: Long,
    val versionName: String,
    val signers: Set<String>,
)

@Singleton
class ApkInstaller @Inject constructor(
    @ApplicationContext private val context: Context,
    private val settings: SettingsRepository,
) {
    private val io: CoroutineDispatcher = Dispatchers.IO

    private val _states = MutableStateFlow<Map<String, InstallState>>(emptyMap())
    val states: StateFlow<Map<String, InstallState>> = _states.asStateFlow()

    private val sessions = ConcurrentHashMap<Int, String>()

    private val sessionPackages = ConcurrentHashMap<Int, String>()

    private val sessionSigners = ConcurrentHashMap<Int, Set<String>>()

    private val signerCache = ConcurrentHashMap<String, Set<String>>()

    private var ownSignerCache: Set<String>? = null

    private var receiver: BroadcastReceiver? = null

    @Synchronized
    private fun ensureReceiver() {
        if (receiver != null) return
        val created = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context?, intent: Intent?) {
                if (intent == null) return
                val statusCode = intent.getIntExtra(PackageInstaller.EXTRA_STATUS, -1)

                if (intent.action == ACTION_UNINSTALL_RESULT) {
                    val taskId = intent.getStringExtra(EXTRA_TASK_ID) ?: return
                    val packageName = intent.getStringExtra(EXTRA_PACKAGE_NAME)
                    val message = intent.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE)

                    if (statusCode == PackageInstaller.STATUS_PENDING_USER_ACTION) {
                        val confirm = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            intent.getParcelableExtra(Intent.EXTRA_INTENT, Intent::class.java)
                        } else {
                            @Suppress("DEPRECATION")
                            intent.getParcelableExtra(Intent.EXTRA_INTENT)
                        }
                        if (confirm != null) {
                            confirm.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            runCatching { context.startActivity(confirm) }
                            setState(taskId, InstallState.Installing)
                            return
                        }
                    }

                    val stillInstalled = packageName != null &&
                        runCatching { installedInfo(context.packageManager, packageName) }.isSuccess
                    if (statusCode == PackageInstaller.STATUS_SUCCESS || !stillInstalled) {
                        setState(taskId, InstallState.Idle)
                    } else {
                        setState(
                            taskId,
                            InstallState.Failed(
                                message?.takeIf { it.isNotBlank() }
                                    ?: "The app could not be uninstalled. Try again from Settings.",
                            ),
                        )
                    }
                    return
                }

                val sessionId = intent.getIntExtra(PackageInstaller.EXTRA_SESSION_ID, -1)
                val taskId = sessions[sessionId] ?: return
                val status = intent.getIntExtra(PackageInstaller.EXTRA_STATUS, -1)
                val message = intent.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE)

                if (status == PackageInstaller.STATUS_PENDING_USER_ACTION) {
                    val confirm = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        intent.getParcelableExtra(Intent.EXTRA_INTENT, Intent::class.java)
                    } else {
                        @Suppress("DEPRECATION")
                        intent.getParcelableExtra(Intent.EXTRA_INTENT)
                    }
                    if (confirm != null) {
                        confirm.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        runCatching { context.startActivity(confirm) }
                        setState(taskId, InstallState.Installing)
                    } else {
                        setState(taskId, InstallState.Failed("The system asked for confirmation but sent no prompt"))
                    }
                    return
                }

                sessions.remove(sessionId)
                val installedPackage = sessionPackages.remove(sessionId)
                val expectedSigners = sessionSigners.remove(sessionId).orEmpty()

                setState(
                    taskId,
                    when (status) {
                        PackageInstaller.STATUS_SUCCESS -> InstallState.Installed(
                            owned = installedPackage != null &&
                                ownershipOf(installedPackage, expectedSigners) == Ownership.OURS,
                        )
                        PackageInstaller.STATUS_FAILURE_ABORTED -> InstallState.Failed(
                            "The install was cancelled",
                        )
                        PackageInstaller.STATUS_FAILURE_BLOCKED -> InstallState.Blocked(
                            "The system blocked this install. It may be a test build or blocked by policy.",
                        )
                        PackageInstaller.STATUS_FAILURE_CONFLICT -> InstallState.Blocked(
                            "Another app with the same package name is installed with a different signature. Uninstall it first.",
                        )
                        PackageInstaller.STATUS_FAILURE_INCOMPATIBLE -> InstallState.Blocked(
                            "This build is not compatible with your device.",
                        )
                        PackageInstaller.STATUS_FAILURE_INVALID -> InstallState.Failed(
                            "The downloaded file is not a valid APK.",
                        )
                        PackageInstaller.STATUS_FAILURE_STORAGE -> InstallState.Failed(
                            "Not enough free storage to install this build.",
                        )
                        else -> InstallState.Failed(
                            message?.takeIf { it.isNotBlank() } ?: "The install failed (code $status)",
                        )
                    },
                )
            }
        }
        val filter = IntentFilter(ACTION_INSTALL_RESULT).apply {
            addAction(ACTION_UNINSTALL_RESULT)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            context.registerReceiver(created, filter, Context.RECEIVER_NOT_EXPORTED)
        } else {
            @Suppress("UnspecifiedRegisterReceiverFlag")
            context.registerReceiver(created, filter)
        }
        receiver = created
    }

    fun stateOf(taskId: String): InstallState = _states.value[taskId] ?: InstallState.Idle

    fun ownershipOf(packageName: String, expected: Set<String> = emptySet()): Ownership {
        val installed = installedFacts(packageName) ?: return Ownership.NOT_INSTALLED
        if (installed.signers.isEmpty()) return Ownership.FOREIGN
        val trusted = ownSigners() + expected
        return if (trusted.isNotEmpty() && installed.signers.any { it in trusted }) {
            Ownership.OURS
        } else {
            Ownership.FOREIGN
        }
    }

    fun signersOf(file: File): Set<String> {
        if (!file.exists()) return emptySet()
        val key = file.absolutePath + ":" + file.lastModified() + ":" + file.length()
        signerCache[key]?.let { return it }
        val digests = runCatching { archiveInfo(context.packageManager, file.absolutePath) }
            .getOrNull()
            ?.let { signingDigests(it) }
            .orEmpty()
        signerCache[key] = digests
        return digests
    }

    private fun ownSigners(): Set<String> {
        ownSignerCache?.let { return it }
        val pm = context.packageManager
        val digests = runCatching { installedInfo(pm, context.packageName) }
            .getOrNull()
            ?.let { signingDigests(it) }
            .orEmpty()
        ownSignerCache = digests
        return digests
    }

    fun uninstall(packageName: String, taskId: String, expected: Set<String> = emptySet()): Boolean {
        if (ownershipOf(packageName, expected) != Ownership.OURS) return false
        return runCatching {
            ensureReceiver()
            val requestCode = packageName.hashCode()
            val intent = Intent(ACTION_UNINSTALL_RESULT)
                .setPackage(context.packageName)
                .putExtra(EXTRA_TASK_ID, taskId)
                .putExtra(EXTRA_PACKAGE_NAME, packageName)
            val pending = android.app.PendingIntent.getBroadcast(
                context,
                requestCode,
                intent,
                android.app.PendingIntent.FLAG_UPDATE_CURRENT or android.app.PendingIntent.FLAG_MUTABLE,
            )
            context.packageManager.packageInstaller
                .uninstall(packageName, pending.intentSender)
            true
        }.getOrElse {
            setState(taskId, InstallState.Failed(it.message ?: "The app could not be uninstalled"))
            false
        }
    }

    fun openApp(packageName: String, expected: Set<String> = emptySet()): Boolean {
        if (ownershipOf(packageName, expected) != Ownership.OURS) return false
        val intent = context.packageManager.getLaunchIntentForPackage(packageName) ?: return false
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return runCatching { context.startActivity(intent) }.isSuccess
    }

    fun canInstallPackages(): Boolean =
        context.packageManager.canRequestPackageInstalls()

    fun openInstallPermissionSettings() {
        val intent = Intent(
            Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
            Uri.parse("package:${context.packageName}"),
        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { context.startActivity(intent) }
    }

    fun reset(taskId: String) {
        declinedExternal.remove(taskId)
        _states.update { it - taskId }
    }

    fun clearNeedsPermission() {
        _states.update { states ->
            if (states.none { it.value == InstallState.NeedsPermission }) {
                states
            } else {
                states.mapValues { (_, state) ->
                    if (state == InstallState.NeedsPermission) InstallState.Idle else state
                }
            }
        }
    }

    fun clearAsking() {
        _states.update { states ->
            if (states.none { it.value == InstallState.AskingInstall }) {
                states
            } else {
                states.mapValues { (_, state) ->
                    if (state == InstallState.AskingInstall) InstallState.Idle else state
                }
            }
        }
    }

    suspend fun install(task: DownloadTask, apkFile: File) = installInternal(task, apkFile, null)

    suspend fun installWith(task: DownloadTask, apkFile: File, packageName: String) =
        installInternal(task, apkFile, packageName)

    private suspend fun installInternal(
        task: DownloadTask,
        apkFile: File,
        chosen: String?,
    ) = withContext(io) {
        if (!apkFile.exists() || apkFile.length() == 0L) {
            setState(task.id, InstallState.Failed("The downloaded file is missing"))
            return@withContext
        }
        setState(task.id, InstallState.Checking)

        val apk = runCatching { readApk(apkFile) }.getOrNull()
        if (apk == null) {
            setState(task.id, InstallState.Failed("The downloaded file is not a valid APK"))
            return@withContext
        }

        if (task.packageName.isNotBlank() && apk.packageName != task.packageName) {
            setState(
                task.id,
                InstallState.Failed(
                    "This file is ${apk.packageName}, not ${task.packageName}",
                ),
            )
            return@withContext
        }

        val installed = installedFacts(apk.packageName)

        if (apk.abis.isNotEmpty()) {
            val deviceAbis = Build.SUPPORTED_ABIS.toSet()
            if (apk.abis.none { it in deviceAbis }) {
                setState(
                    task.id,
                    InstallState.Blocked(
                        "This build is for ${apk.abis.joinToString(", ")}, which your phone does not support.",
                    ),
                )
                return@withContext
            }
        }

        if (installed != null && installed.signers.isNotEmpty() && apk.signers.isNotEmpty()) {
            val shared = installed.signers.intersect(apk.signers)
            if (shared.isEmpty()) {
                setState(
                    task.id,
                    InstallState.Blocked(
                        "${displayName(apk.packageName)} is already installed with a different signature. Uninstall it first, then install this build.",
                    ),
                )
                return@withContext
            }
        }

        if (installed != null && apk.versionCode < installed.versionCode) {
            setState(
                task.id,
                InstallState.Blocked(
                    "Version ${installed.versionName} is already installed, and this build (${apk.versionName}) is older. Uninstall it first to go back.",
                ),
            )
            return@withContext
        }

        val mode = settings.installMode.value

        if (chosen == null && mode == InstallMode.ASK) {
            setState(task.id, InstallState.AskingInstall)
            return@withContext
        }

        val picked = when {
            chosen != null -> chosen
            mode == InstallMode.EXTERNAL -> settings.installerPackage.value
            else -> ""
        }

        if (picked.isNotBlank() && task.id !in declinedExternal) {
            when (handOff(task, apkFile, picked)) {
                HandOffResult.OK -> return@withContext
                HandOffResult.GONE -> {
                    settings.setInstallerPackage("")
                    declinedExternal.add(task.id)
                }
                HandOffResult.REFUSED -> declinedExternal.add(task.id)
            }
        }

        if (chosen == null && mode == InstallMode.AUTO && RootShell.available()) {
            if (installAsRoot(task, apkFile, apk)) return@withContext
        }

        if (!canInstallPackages()) {
            setState(task.id, InstallState.NeedsPermission)
            return@withContext
        }

        setState(task.id, InstallState.Installing)

        val installer = context.packageManager.packageInstaller
        val params = PackageInstaller.SessionParams(
            PackageInstaller.SessionParams.MODE_FULL_INSTALL,
        ).apply {
            setAppPackageName(apk.packageName)
            setSize(apkFile.length())
        }

        val sessionId = runCatching { installer.createSession(params) }.getOrElse { error ->
            setState(task.id, InstallState.Failed(error.message ?: "Could not open an install session"))
            return@withContext
        }
        sessions[sessionId] = task.id
        sessionPackages[sessionId] = apk.packageName
        sessionSigners[sessionId] = apk.signers

        try {
            installer.openSession(sessionId).use { session ->
                apkFile.inputStream().use { input ->
                    session.openWrite("base.apk", 0, apkFile.length()).use { output ->
                        input.copyTo(output)
                        session.fsync(output)
                    }
                }
                ensureReceiver()
                val intent = Intent(ACTION_INSTALL_RESULT).setPackage(context.packageName)
                val pending = android.app.PendingIntent.getBroadcast(
                    context,
                    sessionId,
                    intent,
                    android.app.PendingIntent.FLAG_UPDATE_CURRENT or android.app.PendingIntent.FLAG_MUTABLE,
                )
                session.commit(pending.intentSender)
            }
        } catch (error: Exception) {
            runCatching { installer.abandonSession(sessionId) }
            sessions.remove(sessionId)
            sessionPackages.remove(sessionId)
            sessionSigners.remove(sessionId)
            setState(task.id, InstallState.Failed(error.message ?: "The install could not be started"))
        }
    }


    private suspend fun installAsRoot(task: DownloadTask, apkFile: File, apk: ApkFacts): Boolean {
        setState(task.id, InstallState.Installing)
        val quoted = "'" + apkFile.absolutePath.replace("'", "'\\''") + "'"
        val result = withContext(io) { RootShell.run("pm install -r $quoted") }
        val out = (result.out + result.err).trim()
        return when {
            result.ok && out.contains("Success", ignoreCase = true) -> {
                setState(
                    task.id,
                    InstallState.Installed(
                        owned = ownershipOf(apk.packageName, apk.signers) == Ownership.OURS,
                    ),
                )
                true
            }
            else -> false
        }
    }


    private enum class HandOffResult { OK, GONE, REFUSED }

    private val declinedExternal = ConcurrentHashMap.newKeySet<String>()

    private fun handOff(
        task: DownloadTask,
        apkFile: File,
        packageName: String,
    ): HandOffResult {
        val pm = context.packageManager
        val label = runCatching {
            pm.getApplicationLabel(pm.getApplicationInfo(packageName, 0)).toString()
        }.getOrNull()?.takeIf { it.isNotBlank() } ?: packageName

        val info = runCatching { pm.getApplicationInfo(packageName, 0) }.getOrNull()
            ?: return HandOffResult.GONE
        if (!info.enabled) return HandOffResult.GONE

        val uri = runCatching {
            androidx.core.content.FileProvider.getUriForFile(
                context,
                context.packageName + ".files",
                apkFile,
            )
        }.getOrNull() ?: return HandOffResult.REFUSED

        val view = Intent(Intent.ACTION_VIEW)
        view.setDataAndType(uri, APK_MIME)
        view.setPackage(packageName)
        view.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)

        val install = Intent(Intent.ACTION_INSTALL_PACKAGE)
        install.setDataAndType(uri, APK_MIME)
        install.setPackage(packageName)
        install.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)

        val target = when {
            runCatching { context.startActivity(view) }.isSuccess -> true
            runCatching { context.startActivity(install) }.isSuccess -> true
            else -> false
        }

        if (!target) return HandOffResult.REFUSED
        setState(task.id, InstallState.HandedOff(label))
        return HandOffResult.OK
    }


    private fun readApk(file: File): ApkFacts? {
        val pm = context.packageManager
        val info = archiveInfo(pm, file.absolutePath) ?: return null

        val signers = signingDigests(info)
        val abis = runCatching {
            java.util.zip.ZipFile(file).use { zip ->
                zip.entries().asSequence()
                    .mapNotNull { entry ->
                        if (!entry.name.startsWith("lib/")) return@mapNotNull null
                        entry.name.removePrefix("lib/").substringBefore('/').ifBlank { null }
                    }
                    .distinct()
                    .toList()
            }
        }.getOrDefault(emptyList())

        return ApkFacts(
            packageName = info.packageName,
            versionCode = versionCodeOf(info),
            versionName = info.versionName.orEmpty(),
            signers = signers,
            abis = abis,
        )
    }

    private fun installedFacts(packageName: String): InstalledFacts? {
        val pm = context.packageManager
        val info = runCatching { installedInfo(pm, packageName) }.getOrNull() ?: return null
        return InstalledFacts(
            packageName = info.packageName,
            versionCode = versionCodeOf(info),
            versionName = info.versionName.orEmpty(),
            signers = signingDigests(info),
        )
    }

    private fun displayName(packageName: String): String =
        runCatching {
            val pm = context.packageManager
            installedInfo(pm, packageName).applicationInfo?.loadLabel(pm)?.toString()
        }.getOrNull()?.takeIf { it.isNotBlank() } ?: packageName

    @Suppress("DEPRECATION")
    private fun archiveInfo(pm: PackageManager, path: String) =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.getPackageArchiveInfo(path, PackageManager.PackageInfoFlags.of(signingFlags()))
        } else {
            pm.getPackageArchiveInfo(path, signingFlags().toInt())
        }

    @Suppress("DEPRECATION")
    private fun installedInfo(pm: PackageManager, packageName: String) =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.getPackageInfo(packageName, PackageManager.PackageInfoFlags.of(signingFlags()))
        } else {
            pm.getPackageInfo(packageName, signingFlags().toInt())
        }

    @Suppress("DEPRECATION")
    private fun signingFlags(): Long =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            PackageManager.GET_SIGNING_CERTIFICATES.toLong()
        } else {
            PackageManager.GET_SIGNATURES.toLong()
        }

    @Suppress("DEPRECATION")
    private fun versionCodeOf(info: android.content.pm.PackageInfo): Long =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            info.longVersionCode
        } else {
            info.versionCode.toLong()
        }

    @Suppress("DEPRECATION")
    private fun signingDigests(info: android.content.pm.PackageInfo): Set<String> {
        val certs = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val signing = runCatching { info.signingInfo }.getOrNull() ?: return emptySet()
            runCatching {
                if (signing.hasMultipleSigners()) {
                    signing.apkContentsSigners
                } else {
                    signing.signingCertificateHistory
                }
            }.getOrNull()
        } else {
            info.signatures
        } ?: return emptySet()

        return certs.mapNotNull { cert ->
            runCatching {
                val digest = MessageDigest.getInstance("SHA-256").digest(cert.toByteArray())
                digest.joinToString("") { byte -> "%02x".format(byte) }
            }.getOrNull()
        }.toSet()
    }

    private fun setState(taskId: String, state: InstallState) {
        _states.update { it + (taskId to state) }
    }

    private companion object {
        const val ACTION_INSTALL_RESULT = "com.xc3fff0e.xmanager.INSTALL_RESULT"
        const val APK_MIME = "application/vnd.android.package-archive"
        const val ACTION_UNINSTALL_RESULT = "com.xc3fff0e.xmanager.UNINSTALL_RESULT"
        const val EXTRA_TASK_ID = "com.xc3fff0e.xmanager.extra.TASK_ID"
        const val EXTRA_PACKAGE_NAME = "com.xc3fff0e.xmanager.extra.PACKAGE_NAME"
    }
}
