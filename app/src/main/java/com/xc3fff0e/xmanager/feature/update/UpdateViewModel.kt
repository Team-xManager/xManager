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

@HiltViewModel
class UpdateViewModel @Inject constructor(
    private val updates: UpdateChecker,
    private val downloads: DownloadManager,
    @ApplicationContext private val context: Context,
) : ViewModel() {

    val pending: StateFlow<GitHubRelease?> = updates.pendingDialog

    val installedVersion: String get() = updates.installedVersion()

    private var checked = false

    private val _started = MutableStateFlow(false)

    val started: StateFlow<Boolean> = _started.asStateFlow()

    fun checkOnLaunch() {
        if (checked) return
        checked = true
        viewModelScope.launch { updates.checkOnLaunch() }
    }

    fun dismiss() = updates.consumeDialog()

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
