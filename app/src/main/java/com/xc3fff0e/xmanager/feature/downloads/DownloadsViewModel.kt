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
import com.xc3fff0e.xmanager.data.settings.InstallMode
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
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class DownloadsUiState(
    val active: List<DownloadTask> = emptyList(),
    val history: List<DownloadTask> = emptyList(),
    val speedBps: Long = 0L,
    val installStates: Map<String, InstallState> = emptyMap(),
    val canInstall: Boolean = true,
    val ownership: Map<String, Ownership> = emptyMap(),
    val chooserApps: List<InstallerApp>? = null,
    val askEveryTime: Boolean = false,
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

    private val chooserApps = MutableStateFlow<List<InstallerApp>?>(null)

    private val ownership = MutableStateFlow<Map<String, Ownership>>(emptyMap())

    init {
        viewModelScope.launch {
            installer.states.collect { refreshOwnership() }
        }
        viewModelScope.launch {
            settings.installMode.collect { mode ->
                if (mode != InstallMode.ASK) installer.clearAsking()
            }
        }
    }

    private val askEveryTime: StateFlow<Boolean> = settings.installMode
        .map { it == InstallMode.ASK }
        .stateIn(viewModelScope, SharingStarted.Eagerly, settings.installMode.value == InstallMode.ASK)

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
        askEveryTime,
    ) { snap, order, apps, ask ->
        val (active, history) = snap.tasks.partition { it.status.isActiveOrPaused() }
        DownloadsUiState(
            active = active.sortedForDownloads(order),
            history = history.sortedForDownloads(order),
            speedBps = snap.speed,
            installStates = snap.installs,
            canInstall = snap.allowed,
            ownership = snap.owned,
            chooserApps = apps,
            askEveryTime = ask,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), DownloadsUiState())

    fun refreshPermission() {
        val allowed = installer.canInstallPackages()
        canInstall.value = allowed
        if (allowed) installer.clearNeedsPermission()
        refreshOwnership()
    }

    private fun refreshOwnership() {
        viewModelScope.launch {
            val tasks = downloads.tasks.value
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

    fun loadChooserApps() {
        if (chooserApps.value != null) return
        viewModelScope.launch {
            chooserApps.value = runCatching { externalInstallers.list() }.getOrDefault(emptyList())
        }
    }

    fun installWith(task: DownloadTask, packageName: String) {
        viewModelScope.launch {
            installer.installWith(task, downloads.apkFile(task), packageName)
            refreshOwnership()
        }
    }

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

private fun DownloadStatus.isActiveOrPaused(): Boolean =
    this == DownloadStatus.QUEUED || this == DownloadStatus.RUNNING || this == DownloadStatus.PAUSED
