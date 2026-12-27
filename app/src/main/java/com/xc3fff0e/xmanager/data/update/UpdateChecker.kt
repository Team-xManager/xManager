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

/** What a release check concluded. */
sealed interface UpdateOutcome {
    /** GitHub has a release newer than the one installed. */
    data class Available(val release: GitHubRelease, val installedVersion: String) : UpdateOutcome

    /** The installed build is the newest published one. */
    data class UpToDate(val release: GitHubRelease, val installedVersion: String) : UpdateOutcome

    /** The network or GitHub failed; the message says which. */
    data class Failed(val message: String) : UpdateOutcome
}

/**
 * Compares xManager's installed version against the newest release on GitHub.
 *
 * The check is the single source of truth for the Updates section and for the
 * launch-time "new version" dialog, so both always agree. Results are written
 * to preferences: without that, "Last checked" and "Last seen release" were
 * blank every time the app was killed, and the comparison had nothing to
 * compare against on a cold start.
 */
@Singleton
class UpdateChecker @Inject constructor(
    private val github: GitHubRepository,
    private val settings: SettingsRepository,
    @ApplicationContext private val context: Context,
) {
    /** One check at a time, so the launch check and a manual tap cannot race. */
    private val mutex = Mutex()

    private val _outcome = MutableStateFlow<UpdateOutcome?>(null)
    val outcome: StateFlow<UpdateOutcome?> = _outcome.asStateFlow()

    /** The release the user has not been shown yet, for the launch dialog. */
    private val _pendingDialog = MutableStateFlow<GitHubRelease?>(null)
    val pendingDialog: StateFlow<GitHubRelease?> = _pendingDialog.asStateFlow()

    /** The version name installed right now, e.g. `6.0`. */
    fun installedVersion(): String = runCatching {
        context.packageManager.getPackageInfo(context.packageName, 0).versionName
    }.getOrNull()?.takeIf { it.isNotBlank() } ?: "0"

    /**
     * Asks GitHub for the newest release and decides whether it is newer than
     * what is installed. [showDialog] allows the launch-time dialog to be raised
     * when a release has not been shown to the user yet.
     */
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
            // A release is only "already shown" for the build that showed it.
            // Comparing the tag alone meant a marker written by an older build
            // silenced the dialog forever, even after the app was updated.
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

    /** The launch-time check, only when the user allows it. */
    suspend fun checkOnLaunch() {
        if (!settings.launchCheck.value) return
        runCatching { check(showDialog = true) }
    }

    /** The dialog has been seen; do not raise it again for this release. */
    fun consumeDialog() {
        val tag = _pendingDialog.value?.let { it.tag.ifBlank { it.name } }.orEmpty()
        if (tag.isNotBlank()) settings.recordNotifiedRelease(tag, installedVersion())
        _pendingDialog.value = null
    }

    /** Keeps the last result after a process restart so the card is not blank. */
    fun lastKnown(): UpdateOutcome? = _outcome.value

    companion object {
        /**
         * True when [candidate] is a later release than [installed]. Both are
         * version names such as `6.0`, `6.1.2` or a tag like `v6.0`; the
         * comparison is numeric per segment so `6.10` beats `6.9`.
         */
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
