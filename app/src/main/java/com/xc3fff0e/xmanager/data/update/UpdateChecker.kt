package com.xc3fff0e.xmanager.data.update

import android.content.Context
import com.xc3fff0e.xmanager.core.network.ApiResult
import com.xc3fff0e.xmanager.data.github.GitHubRelease
import com.xc3fff0e.xmanager.data.github.GitHubRepository
import com.xc3fff0e.xmanager.data.settings.SettingsRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

sealed interface UpdateOutcome {
    data class Available(val release: GitHubRelease, val installedVersion: String) : UpdateOutcome

    data class UpToDate(val release: GitHubRelease, val installedVersion: String) : UpdateOutcome

    data class Failed(val message: String) : UpdateOutcome
}

@Singleton
class UpdateChecker @Inject constructor(
    private val github: GitHubRepository,
    private val settings: SettingsRepository,
    @ApplicationContext private val context: Context,
) {
    private val mutex = Mutex()

    private val _outcome = MutableStateFlow<UpdateOutcome?>(null)
    val outcome: StateFlow<UpdateOutcome?> = _outcome.asStateFlow()

    private val _pendingDialog = MutableStateFlow<GitHubRelease?>(null)
    val pendingDialog: StateFlow<GitHubRelease?> = _pendingDialog.asStateFlow()

    fun installedVersion(): String = runCatching {
        context.packageManager.getPackageInfo(context.packageName, 0).versionName
    }.getOrNull()?.takeIf { it.isNotBlank() } ?: "0"

    suspend fun check(showDialog: Boolean = false): UpdateOutcome = mutex.withLock {
        val installed = installedVersion()
        val result = github.latestRelease()
        val outcome = when (result) {
            is ApiResult.Success -> {
                val release = result.data
                val tag = release.tag.ifBlank { release.name }
                if (tag.isNotBlank()) settings.recordReleaseCheck(tag)
                if (isNewer(installed, tag)) {
                    UpdateOutcome.Available(release, installed)
                } else {
                    UpdateOutcome.UpToDate(release, installed)
                }
            }
            is ApiResult.Error -> UpdateOutcome.Failed(result.message)
        }
        _outcome.value = outcome

        if (showDialog) {
            val release = (outcome as? UpdateOutcome.Available)?.release
            val tag = release?.let { it.tag.ifBlank { it.name } }.orEmpty()
            val alreadyShown = settings.lastNotifiedRelease.value == tag &&
                settings.lastNotifiedInstalled.value == installed
            _pendingDialog.value = if (release != null && tag.isNotBlank() && !alreadyShown) {
                release
            } else {
                null
            }
        }
        outcome
    }

    suspend fun checkOnLaunch() {
        if (!settings.launchCheck.value) return
        runCatching { check(showDialog = true) }
    }

    fun consumeDialog() {
        val tag = _pendingDialog.value?.let { it.tag.ifBlank { it.name } }.orEmpty()
        if (tag.isNotBlank()) settings.recordNotifiedRelease(tag, installedVersion())
        _pendingDialog.value = null
    }

    fun lastKnown(): UpdateOutcome? = _outcome.value

    companion object {
        fun isNewer(installed: String, candidate: String): Boolean {
            val a = segments(installed)
            val b = segments(candidate)
            if (b.isEmpty()) return false
            val size = maxOf(a.size, b.size)
            for (i in 0 until size) {
                val left = a.getOrElse(i) { 0 }
                val right = b.getOrElse(i) { 0 }
                if (right != left) return right > left
            }
            return false
        }

        private fun segments(raw: String): List<Int> =
            raw.trim()
                .removePrefix("v")
                .removePrefix("V")
                .substringBefore('-')
                .substringBefore('+')
                .split('.')
                .mapNotNull { it.takeWhile(Char::isDigit).toIntOrNull() }
    }
}
