package com.xc3fff0e.xmanager.feature.update

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.xc3fff0e.xmanager.data.download.DownloadManager
import com.xc3fff0e.xmanager.data.github.GitHubRelease
import com.xc3fff0e.xmanager.data.update.UpdateChecker
import com.xc3fff0e.xmanager.domain.model.DownloadTask
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * Drives the launch-time "new version" dialog. The check itself lives in
 * [UpdateChecker]; this only decides what the user sees and turns "Download
 * now" into a normal download task, so the update travels the same route as
 * every other build (Downloads tab, progress, in-app install).
 */
@HiltViewModel
class UpdateViewModel @Inject constructor(
    private val updates: UpdateChecker,
    private val downloads: DownloadManager,
    @ApplicationContext private val context: Context,
) : ViewModel() {

    /** The release to show, or null when there is nothing new to tell. */
    val pending: StateFlow<GitHubRelease?> = updates.pendingDialog

    /** The installed version, for the dialog's "you have" line. */
    val installedVersion: String get() = updates.installedVersion()

    /** True once the launch check has run, so it never runs twice per process. */
    private var checked = false

    private val _started = MutableStateFlow(false)

    /** True after "Download now" was tapped, so the caller can jump to Downloads. */
    val started: StateFlow<Boolean> = _started.asStateFlow()

    /** Runs the launch check once, when the user allows it. */
    fun checkOnLaunch() {
        if (checked) return
        checked = true
        viewModelScope.launch { updates.checkOnLaunch() }
    }

    /** Later: remember this release so the dialog stays away. */
    fun dismiss() = updates.consumeDialog()

    /**
     * Queues the release's APK. Returns false only when the release carries no
     * APK asset, so the caller can fall back to opening the release page.
     *
     * A build already sitting in the list is still a success: [DownloadManager.enqueue]
     * answers false for a task that is queued, running or already finished, and
     * treating that as "no asset" sent the user to the browser instead of the
     * Downloads tab.
     */
    fun download(release: GitHubRelease): Boolean {
        val url = release.apkUrl ?: return false
        val tag = release.tag.ifBlank { release.name }
        val task = DownloadTask(
            id = "self:${tag}",
            appId = "self",
            appName = context.getString(com.xc3fff0e.xmanager.R.string.app_name),
            packageName = context.packageName,
            versionName = tag,
            fileName = "xManager-$tag.apk",
            url = url,
            resumable = true,
            selfUpdate = true,
        )
        downloads.enqueue(task)
        updates.consumeDialog()
        _started.value = true
        return true
    }

    fun consumeStarted() {
        _started.value = false
    }
}
