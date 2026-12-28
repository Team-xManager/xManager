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

/** Who signed the copy of a package that is already on the phone. */
enum class Ownership {
    /** Not installed at all. */
    NOT_INSTALLED,

    /** Signed with xManager's own certificate — ours to update or remove. */
    OURS,

    /** Signed by somebody else (Spotify, ReVanced, another patcher). Hands off. */
    FOREIGN,
}

/** What the app knows about installing one downloaded APK. */
@Serializable
sealed interface InstallState {
    data object Idle : InstallState

    /** Reading the APK and comparing it with what is already on the phone. */
    data object Checking : InstallState

    /** The session is open and the APK is being copied into it. */
    data object Installing : InstallState

    /**
     * The build is on the phone. [owned] is true when the copy installed there
     * carries xManager's own signing certificate, which is what lets us offer
     * Uninstall and Open without touching somebody else's app.
     */
    data class Installed(val owned: Boolean = false) : InstallState

    /** The user must allow xManager to install apps before this can go on. */
    data object NeedsPermission : InstallState

    /**
     * The APK was handed to the installed app the user picked in Settings.
     * That app now owns the confirmation, so nothing more comes back here.
     */
    data class HandedOff(val installerLabel: String) : InstallState

    /**
     * "Ask which installer every time" is on, so the row waits for the user to
     * pick one before anything is committed.
     */
    data object AskingInstall : InstallState

    data class Blocked(val reason: String) : InstallState

    data class Failed(val reason: String) : InstallState
}

/** Facts read out of an APK file sitting on disk. */
data class ApkFacts(
    val packageName: String,
    val versionCode: Long,
    val versionName: String,
    val signers: Set<String>,
    val abis: List<String>,
)

/** What is already installed under the same package name. */
data class InstalledFacts(
    val packageName: String,
    val versionCode: Long,
    val versionName: String,
    val signers: Set<String>,
)

/**
 * Installs a downloaded APK without handing the file to another app.
 *
 * The APK goes into a `PackageInstaller` session owned by xManager: the file
 * never leaves the app, no browser or file manager is involved, and there is
 * no DownloadManager notification. Before committing, the APK is compared with
 * whatever is already installed under the same package name — signature,
 * version code and CPU architecture — so a refusal is explained in plain words
 * instead of a bare "App not installed".
 */
@Singleton
class ApkInstaller @Inject constructor(
    @ApplicationContext private val context: Context,
    private val settings: SettingsRepository,
) {
    private val io: CoroutineDispatcher = Dispatchers.IO

    private val _states = MutableStateFlow<Map<String, InstallState>>(emptyMap())
    val states: StateFlow<Map<String, InstallState>> = _states.asStateFlow()

    /** sessionId → taskId, so the broadcast can be matched back to its row. */
    private val sessions = ConcurrentHashMap<Int, String>()

    /** sessionId → package name, so a finished install can be checked for ownership. */
    private val sessionPackages = ConcurrentHashMap<Int, String>()

    /** sessionId → the signers of the APK we just committed. */
    private val sessionSigners = ConcurrentHashMap<Int, Set<String>>()

    /** file key → signers of a downloaded APK, so we do not re-read the zip. */
    private val signerCache = ConcurrentHashMap<String, Set<String>>()

    /** xManager's own signing certificate, read once. */
    private var ownSignerCache: Set<String>? = null

    private var receiver: BroadcastReceiver? = null

    @Synchronized
    private fun ensureReceiver() {
        if (receiver != null) return
        val created = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context?, intent: Intent?) {
                if (intent == null) return
                val statusCode = intent.getIntExtra(PackageInstaller.EXTRA_STATUS, -1)

                // An uninstall we started: on success the row goes back to
                // "ready to install", since the build is no longer on the phone.
                if (intent.action == ACTION_UNINSTALL_RESULT) {
                    val taskId = intent.getStringExtra(EXTRA_TASK_ID) ?: return
                    val packageName = intent.getStringExtra(EXTRA_PACKAGE_NAME)
                    val message = intent.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE)

                    // Some phones ask the user to confirm the removal. Open that
                    // prompt instead of reporting a failure.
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

                    // The system sometimes sends no status at all. Ask the phone
                    // whether the package is really gone before calling it a
                    // failure, so a removal that worked is never reported as an error.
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
                // Look up without removing: the confirmation branch below still
                // needs the mapping when the real result arrives later.
                val taskId = sessions[sessionId] ?: return
                val status = intent.getIntExtra(PackageInstaller.EXTRA_STATUS, -1)
                val message = intent.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE)

                // Some phones refuse a silent commit and ask the user to confirm
                // first. That confirmation is still driven by xManager, so open
                // it instead of reporting a failure.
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

    /**
     * Who signed the copy of [packageName] sitting on the phone right now.
     * This is the gate for Uninstall and Open. A copy counts as ours when it
     * carries xManager's own certificate, or the certificate of the build we
     * downloaded from our catalogue ([expected]) — a patched Spotify signed by
     * ReVanced is still ours to manage, while the official app from the Play
     * Store is never touched.
     */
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

    /**
     * Signing certificates of a downloaded APK file. A build from our own
     * catalogue is trusted, so the copy installed from it can be opened or
     * removed from here even when another patcher signed it.
     */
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

    /** SHA-256 of xManager's own signing certificate, read from our own package. */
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

    /**
     * Removes a build xManager installed itself. Refuses anything whose
     * signature is not ours, so a foreign app is never uninstalled.
     */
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

    /** Launches an installed build. Only our own signature is opened. */
    fun openApp(packageName: String, expected: Set<String> = emptySet()): Boolean {
        if (ownershipOf(packageName, expected) != Ownership.OURS) return false
        val intent = context.packageManager.getLaunchIntentForPackage(packageName) ?: return false
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return runCatching { context.startActivity(intent) }.isSuccess
    }

    /** True when the system will let xManager start an install at all. */
    fun canInstallPackages(): Boolean =
        context.packageManager.canRequestPackageInstalls()

    /** Opens the system screen where the user grants "install unknown apps". */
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

    /**
     * Drops an "allow installs" refusal that is no longer true. Once the
     * permission is granted, a row still sitting on [InstallState.NeedsPermission]
     * would keep showing the grant prompt even though installing now works.
     */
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

    /**
     * Checks the APK against the phone, then commits it to an install session.
     * Every refusal comes back as a sentence the Downloads screen can show.
     *
     * [chosen] is the installer picked in the chooser: empty means the built-in
     * installer, a package name means that app, and null means follow Settings.
     */
    suspend fun install(task: DownloadTask, apkFile: File) = installInternal(task, apkFile, null)

    /** Installs with an installer the user just picked in the chooser. */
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

        // The catalogue and the file must agree, or something is wrong.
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

        // 1. Architecture: a build with only foreign native code cannot run.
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

        // 2. Signature: a different signer means Android will always refuse.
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

        // 3. Version: installing an older build over a newer one is a downgrade.
        if (installed != null && apk.versionCode < installed.versionCode) {
            setState(
                task.id,
                InstallState.Blocked(
                    "Version ${installed.versionName} is already installed, and this build (${apk.versionName}) is older. Uninstall it first to go back.",
                ),
            )
            return@withContext
        }

        // 4. Permission: without this the system never opens a session.
        if (!canInstallPackages()) {
            setState(task.id, InstallState.NeedsPermission)
            return@withContext
        }

        // 5. Hand-off: when the user picked a third-party installer in
        // Settings, the checked APK goes to that app instead of a session of
        // our own. That app's own confirm screen takes over from here.
        val mode = settings.installMode.value
        val picked = when {
            chosen != null -> chosen
            mode == InstallMode.EXTERNAL -> settings.installerPackage.value
            else -> ""
        }

        // "Ask every time" with nothing chosen yet: park the row on the chooser
        // instead of guessing, so the user picks who installs this build.
        if (chosen == null && mode == InstallMode.ASK) {
            setState(task.id, InstallState.AskingInstall)
            return@withContext
        }

        if (
            picked.isNotBlank() &&
            task.id !in declinedExternal
        ) {
            when (handOff(task, apkFile, picked)) {
                // That app has the file now; its own screens finish the job.
                HandOffResult.OK -> return@withContext
                // The picked app was uninstalled or disabled, so the stored
                // choice is stale: forget it and use the built-in installer.
                HandOffResult.GONE -> {
                    settings.setInstallerPackage("")
                    declinedExternal.add(task.id)
                }
                // It is there but would not take the file. This build goes
                // through the built-in installer; the next one may try again.
                HandOffResult.REFUSED -> declinedExternal.add(task.id)
            }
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

    // ------------------------------------------------------------- hand-off

    private enum class HandOffResult { OK, GONE, REFUSED }

    /**
     * Task ids whose current build already tried the picked installer app and
     * could not be handed over, so the retry goes straight to the built-in
     * path instead of failing on the same app again. Cleared by [reset].
     */
    private val declinedExternal = ConcurrentHashMap.newKeySet<String>()

    /**
     * Gives one downloaded APK to the installer app the user picked.
     *
     * The file is exposed through our own FileProvider (the only folder shared
     * is `downloads/`) and the intent names that one package, so no chooser
     * appears and no other app can catch the file. [HandOffResult] tells the
     * caller whether to keep going with the built-in installer instead.
     */
    private fun handOff(
        task: DownloadTask,
        apkFile: File,
        packageName: String,
    ): HandOffResult {
        val pm = context.packageManager
        val label = runCatching {
            pm.getApplicationLabel(pm.getApplicationInfo(packageName, 0)).toString()
        }.getOrNull()?.takeIf { it.isNotBlank() } ?: packageName

        // Gone, disabled or never really there.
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

        // Some installers only answer the older INSTALL_PACKAGE intent.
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

    // ------------------------------------------------------------- reading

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

    /** API 28 added signing history; older systems only have the bare signatures. */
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

    /** SHA-256 of every signing certificate, hex encoded. */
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
