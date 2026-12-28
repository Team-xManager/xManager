package com.xc3fff0e.xmanager.feature.downloads

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.xc3fff0e.xmanager.core.util.sortedForDownloads
import com.xc3fff0e.xmanager.data.download.DownloadManager
import com.xc3fff0e.xmanager.data.install.ApkInstaller
import com.xc3fff0e.xmanager.data.install.ExternalInstallers
import com.xc3fff0e.xmanager.data.install.InstallState
import com.xc3fff0e.xmanager.data.install.InstallerApp
import com.xc3fff0e.xmanager.data.install.Ownership
import com.xc3fff0e.xmanager.data.settings.SettingsRepository
import com.xc3fff0e.xmanager.domain.model.DownloadStatus
import com.xc3fff0e.xmanager.domain.model.DownloadTask
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class DownloadsUiState(
    /** Running and paused first, then the finished history, newest first. */
    val active: List<DownloadTask> = emptyList(),
    val history: List<DownloadTask> = emptyList(),
    val speedBps: Long = 0L,
    val installStates: Map<String, InstallState> = emptyMap(),
    val canInstall: Boolean = true,
    /** taskId → who signed the copy of that package sitting on the phone. */
    val ownership: Map<String, Ownership> = emptyMap(),
    /** Installer apps on the phone, for the "ask every time" chooser. */
    val chooserApps: List<InstallerApp>? = null,
)

@HiltViewModel
class DownloadsViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val downloads: DownloadManager,
    private val installer: ApkInstaller,
    private val settings: SettingsRepository,
    private val externalInstallers: ExternalInstallers,
) : ViewModel() {

    private val canInstall = MutableStateFlow(installer.canInstallPackages())

    /**
     * The installer apps on the phone. Read on demand: only the "ask every
     * time" chooser needs them, so nothing is scanned for ordinary installs.
     */
    private val chooserApps = MutableStateFlow<List<InstallerApp>?>(null)

    /** Re-read on every tab visit: the phone's app list changes under us. */
    private val ownership = MutableStateFlow<Map<String, Ownership>>(emptyMap())

    init {
        // An install or uninstall finishes through a broadcast, long after the
        // call that started it returned, so re-read ownership whenever the
        // installer reports a new state.
        viewModelScope.launch {
            installer.states.collect { refreshOwnership() }
        }
    }

    private data class TaskSnapshot(
        val tasks: List<DownloadTask>,
        val speed: Long,
        val installs: Map<String, InstallState>,
        val allowed: Boolean,
        val owned: Map<String, Ownership>,
    )

    private val snapshot = combine(
        downloads.tasks,
        downloads.speedBps,
        installer.states,
        canInstall,
        ownership,
    ) { tasks, speed, installs, allowed, owned ->
        TaskSnapshot(tasks, speed, installs, allowed, owned)
    }

    val uiState: StateFlow<DownloadsUiState> = combine(
        snapshot,
        settings.downloadSort,
        chooserApps,
    ) { snap, order, apps ->
        val (active, history) = snap.tasks.partition { it.status.isActiveOrPaused() }
        DownloadsUiState(
            active = active.sortedForDownloads(order),
            history = history.sortedForDownloads(order),
            speedBps = snap.speed,
            installStates = snap.installs,
            canInstall = snap.allowed,
            ownership = snap.owned,
            chooserApps = apps,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), DownloadsUiState())

    /** Called when the tab is shown again: the user may have granted access. */
    fun refreshPermission() {
        val allowed = installer.canInstallPackages()
        canInstall.value = allowed
        // A row refused earlier because of the missing permission should go
        // back to a normal Install button once the permission is there.
        if (allowed) installer.clearNeedsPermission()
        refreshOwnership()
    }

    /**
     * Reads who signed each downloaded build's package on the phone. A build
     * we downloaded from our catalogue is trusted by its own certificate, so a
     * patched Spotify signed by ReVanced still counts as ours to manage.
     */
    private fun refreshOwnership() {
        viewModelScope.launch {
            val tasks = downloads.tasks.value
            // Reading each downloaded APK's signing certificate touches the
            // disk, so the whole sweep runs on the IO dispatcher instead of
            // blocking the frame that opened the Downloads tab.
            val owned = withContext(Dispatchers.IO) {
                tasks.associate { task ->
                    task.id to installer.ownershipOf(
                        task.packageName,
                        installer.signersOf(downloads.apkFile(task)),
                    )
                }
            }
            ownership.value = owned
        }
    }

    fun pause(task: DownloadTask) = downloads.pause(task.id)

    fun resume(task: DownloadTask) = downloads.resume(task.id)

    fun stop(task: DownloadTask) = downloads.stop(task.id)

    fun remove(task: DownloadTask) {
        installer.reset(task.id)
        downloads.remove(task.id)
    }

    fun clearFinished() = downloads.clearFinished()

    fun install(task: DownloadTask) {
        viewModelScope.launch {
            installer.install(task, downloads.apkFile(task))
            refreshOwnership()
        }
    }

    /** Reads the installer apps the chooser offers, once the row asks for them. */
    fun loadChooserApps() {
        if (chooserApps.value != null) return
        viewModelScope.launch {
            chooserApps.value = runCatching { externalInstallers.list() }.getOrDefault(emptyList())
        }
    }

    /**
     * Installs with the installer the user just chose. An empty package name
     * means the built-in installer.
     */
    fun installWith(task: DownloadTask, packageName: String) {
        viewModelScope.launch {
            installer.installWith(task, downloads.apkFile(task), packageName)
            refreshOwnership()
        }
    }

    /** Removes a build xManager installed itself. Refuses a foreign signature. */
    fun uninstall(task: DownloadTask) {
        viewModelScope.launch {
            val signers = withContext(Dispatchers.IO) {
                installer.signersOf(downloads.apkFile(task))
            }
            installer.uninstall(task.packageName, task.id, signers)
            refreshOwnership()
        }
    }

    fun openApp(task: DownloadTask) {
        viewModelScope.launch {
            val signers = withContext(Dispatchers.IO) {
                installer.signersOf(downloads.apkFile(task))
            }
            installer.openApp(task.packageName, signers)
        }
    }

    fun openPermissionSettings() {
        installer.openInstallPermissionSettings()
    }
}

/** Queued, running and paused belong in the "now" section; the rest is history. */
private fun DownloadStatus.isActiveOrPaused(): Boolean =
    this == DownloadStatus.QUEUED || this == DownloadStatus.RUNNING || this == DownloadStatus.PAUSED
