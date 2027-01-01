package com.xc3fff0e.xmanager.feature.settings

import android.content.Context
import android.os.PowerManager
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.xc3fff0e.xmanager.core.network.ApiResult
import com.xc3fff0e.xmanager.core.util.formatReleaseNotes
import com.xc3fff0e.xmanager.data.backend.BackendRepository
import com.xc3fff0e.xmanager.data.catalogue.CatalogueRepository
import com.xc3fff0e.xmanager.data.download.DownloadManager
import com.xc3fff0e.xmanager.data.github.GitHubContributor
import com.xc3fff0e.xmanager.data.github.GitHubRepository
import com.xc3fff0e.xmanager.data.install.ExternalInstallers
import com.xc3fff0e.xmanager.data.install.InstallerApp
import com.xc3fff0e.xmanager.data.notify.BuildNotifier
import com.xc3fff0e.xmanager.data.notify.BuildWatchScheduler
import com.xc3fff0e.xmanager.data.kofi.KoFiRepository
import com.xc3fff0e.xmanager.data.settings.Accent
import com.xc3fff0e.xmanager.data.settings.InstallMode
import com.xc3fff0e.xmanager.data.settings.SettingsRepository
import com.xc3fff0e.xmanager.data.settings.SortOrder
import com.xc3fff0e.xmanager.data.settings.ThemeMode
import com.xc3fff0e.xmanager.data.update.UpdateChecker
import com.xc3fff0e.xmanager.data.update.UpdateOutcome
import com.xc3fff0e.xmanager.domain.model.DownloadTask
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonObject

data class InstallerAppsState(
    val apps: List<InstallerApp> = emptyList(),
    val loading: Boolean = false,
    val failed: Boolean = false,
)

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val settings: SettingsRepository,
    private val installers: ExternalInstallers,
    private val backend: BackendRepository,
    private val downloads: DownloadManager,
    private val catalogue: CatalogueRepository,
    private val github: GitHubRepository,
    private val kofi: KoFiRepository,
    private val updates: UpdateChecker,
    @ApplicationContext private val context: Context,
) : ViewModel() {

    val themeMode: StateFlow<ThemeMode> = settings.themeMode
    val dynamicColor: StateFlow<Boolean> = settings.dynamicColor
    val accent: StateFlow<Accent> = settings.accent
    val customColor: StateFlow<Int> = settings.customColor
    val wifiOnly: StateFlow<Boolean> = settings.wifiOnly
    val language: StateFlow<String> = settings.language
    val homeSort: StateFlow<SortOrder> = settings.homeSort
    val versionSort: StateFlow<SortOrder> = settings.versionSort
    val downloadSort: StateFlow<SortOrder> = settings.downloadSort
    val updateNotifications: StateFlow<Boolean> = settings.updateNotifications
    val launchCheck: StateFlow<Boolean> = settings.launchCheck

    val installMode: StateFlow<InstallMode> = settings.installMode
    val installerPackage: StateFlow<String> = settings.installerPackage
    val bannerAds: StateFlow<Boolean> = settings.bannerAds
    val interstitialAds: StateFlow<Boolean> = settings.interstitialAds
    val rewardedAds: StateFlow<Boolean> = settings.rewardedAds

    val lastCheckedAt: StateFlow<Long> = settings.lastCheckedAt
    val lastSeenRelease: StateFlow<String> = settings.lastSeenRelease
    val lastNotifiedRelease: StateFlow<String> = settings.lastNotifiedRelease

    private val _customUrls = MutableStateFlow(backend.customUrls().joinToString("\n"))
    val customUrls: StateFlow<String> = _customUrls.asStateFlow()

    private val _status = MutableStateFlow<String?>(null)
    val status: StateFlow<String?> = _status.asStateFlow()

    private val _updateState = MutableStateFlow(UpdateState())
    val updateState: StateFlow<UpdateState> = _updateState.asStateFlow()

    private val _unrestricted = MutableStateFlow(readUnrestricted())
    val unrestricted: StateFlow<Boolean> = _unrestricted.asStateFlow()

    private val _contributors = MutableStateFlow(ContributorsState())
    val contributors: StateFlow<ContributorsState> = _contributors.asStateFlow()

    private val _supporters = MutableStateFlow(SupportersState())
    val supporters: StateFlow<SupportersState> = _supporters.asStateFlow()

    private val _releaseNotes = MutableStateFlow(ReleaseNotesState())
    val releaseNotes: StateFlow<ReleaseNotesState> = _releaseNotes.asStateFlow()

    fun setThemeMode(mode: ThemeMode) = settings.setThemeMode(mode)

    fun setDynamicColor(enabled: Boolean) = settings.setDynamicColor(enabled)

    fun setAccent(accent: Accent) = settings.setAccent(accent)

    fun setCustomColor(color: Int) = settings.setCustomColor(color)

    fun setWifiOnly(enabled: Boolean) = settings.setWifiOnly(enabled)

    fun setLanguage(tag: String) = settings.setLanguage(tag)

    fun setHomeSort(order: SortOrder) = settings.setHomeSort(order)

    fun setVersionSort(order: SortOrder) = settings.setVersionSort(order)

    fun setDownloadSort(order: SortOrder) = settings.setDownloadSort(order)

    fun setUpdateNotifications(enabled: Boolean) {
        settings.setUpdateNotifications(enabled)
        if (enabled) {
            BuildWatchScheduler.enable(context)
        } else {
            BuildWatchScheduler.disable(context)
        }
    }

    fun notificationsAllowed(): Boolean = BuildNotifier.canNotify(context)

    fun setLaunchCheck(enabled: Boolean) = settings.setLaunchCheck(enabled)


    private val _installerApps = MutableStateFlow<InstallerAppsState>(InstallerAppsState())
    val installerApps: StateFlow<InstallerAppsState> = _installerApps.asStateFlow()

    private var appsLoaded = false

    fun loadInstallerApps(force: Boolean = false) {
        if (appsLoaded && !force) return
        appsLoaded = true
        _installerApps.value = InstallerAppsState(loading = true)
        viewModelScope.launch {
            val apps = runCatching { installers.list() }.getOrNull()
            _installerApps.value = if (apps == null) {
                InstallerAppsState(failed = true)
            } else {
                InstallerAppsState(apps = apps)
            }
        }
    }

    fun useBuiltInInstaller() {
        settings.useBuiltInInstaller()
    }

    fun useAutoInstall() {
        if (rootAvailable.value) settings.setAutoInstall(true)
    }

    fun useManualInstall() {
        settings.setManualInstall()
    }

    private val _rootAvailable = MutableStateFlow(false)
    val rootAvailable: StateFlow<Boolean> = _rootAvailable.asStateFlow()

    private var rootChecked = false

    fun checkRoot(force: Boolean = false) {
        if (rootChecked && !force) return
        rootChecked = true
        viewModelScope.launch {
            val available = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                com.xc3fff0e.xmanager.data.install.RootShell.available()
            }
            _rootAvailable.value = available
            if (!available && settings.installMode.value == InstallMode.AUTO) {
                settings.setManualInstall()
            }
        }
    }

    fun setAskInstaller(enabled: Boolean) {
        settings.setAskInstaller(enabled)
    }

    fun pickInstaller(app: InstallerApp) {
        settings.setInstallerPackage(app.packageName)
    }

    fun setBannerAds(enabled: Boolean) = settings.setBannerAds(enabled)

    fun setInterstitialAds(enabled: Boolean) = settings.setInterstitialAds(enabled)

    fun setRewardedAds(enabled: Boolean) = settings.setRewardedAds(enabled)

    fun saveCustomUrls(text: String) {
        val kept = backend.setCustomUrls(text.lines())
        _customUrls.value = kept.joinToString("\n")
        _status.value = if (kept.isEmpty() && text.isNotBlank()) STATUS_URLS_REJECTED else null
    }

    fun clearDownloads() {
        viewModelScope.launch {
            downloads.clearFinished()
            _status.value = STATUS_CLEARED
        }
    }

    fun refreshBatteryState() {
        _unrestricted.value = readUnrestricted()
    }

    fun exportBackupJson(): String {
        val payload = JsonObject(
            settings.exportAll().mapValues { (_, value) ->
                when (value) {
                    is Boolean -> JsonPrimitive(value)
                    is Number -> JsonPrimitive(value)
                    else -> JsonPrimitive(value.toString())
                }
            },
        )
        return payload.toString()
    }

    fun importBackupJson(text: String): Boolean {
        val parsed = runCatching {
            Json.parseToJsonElement(text).jsonObject
        }.getOrNull() ?: return false
        val values = parsed.mapValues { (_, element) ->
            val primitive = element as? JsonPrimitive ?: return@mapValues null
            when {
                primitive.isString -> primitive.content
                primitive.content == "true" -> true
                primitive.content == "false" -> false
                else -> primitive.content.toLongOrNull() ?: primitive.content
            }
        }
        settings.importAll(values)
        return true
    }

    fun checkForUpdates() {
        if (_updateState.value.checking) return
        _updateState.value = _updateState.value.copy(checking = true, message = null)
        viewModelScope.launch {
            val outcome = updates.check(showDialog = false)
            _updateState.value = when (outcome) {
                is UpdateOutcome.Available -> _updateState.value.copy(
                    checking = false,
                    checkedAtMillis = System.currentTimeMillis(),
                    lastSeenRelease = outcome.release.tag.ifBlank { outcome.release.name },
                    latestBody = outcome.release.body,
                    latestUrl = outcome.release.htmlUrl,
                    latestTag = outcome.release.tag.ifBlank { outcome.release.name },
                    latestApkUrl = outcome.release.apkUrl,
                    installedVersion = outcome.installedVersion,
                    message = STATUS_UPDATE_FOUND,
                )
                is UpdateOutcome.UpToDate -> _updateState.value.copy(
                    checking = false,
                    checkedAtMillis = System.currentTimeMillis(),
                    lastSeenRelease = outcome.release.tag.ifBlank { outcome.release.name },
                    latestBody = outcome.release.body,
                    latestUrl = outcome.release.htmlUrl,
                    latestTag = outcome.release.tag.ifBlank { outcome.release.name },
                    latestApkUrl = outcome.release.apkUrl,
                    installedVersion = outcome.installedVersion,
                    message = STATUS_UP_TO_DATE,
                )
                is UpdateOutcome.Failed -> _updateState.value.copy(
                    checking = false,
                    checkedAtMillis = System.currentTimeMillis(),
                    message = STATUS_UPDATE_FAILED,
                )
            }
        }
    }

    fun downloadUpdate(): Boolean {
        val state = _updateState.value
        val url = state.latestApkUrl ?: return false
        val tag = state.latestTag?.takeIf { it.isNotBlank() } ?: return false
        val task = DownloadTask(
            id = "self:$tag",
            appId = "self",
            appName = context.getString(com.xc3fff0e.xmanager.R.string.app_name),
            packageName = context.packageName,
            versionName = tag,
            fileName = "xManager-$tag.apk",
            url = url,
            resumable = true,
            selfUpdate = true,
        )
        return downloads.enqueue(task)
    }

    fun loadReleaseNotes() {
        val current = _releaseNotes.value
        if (current.loading) return
        if (current.loaded && !current.failed) return
        _releaseNotes.value = current.copy(loading = true, failed = false)
        viewModelScope.launch {
            _releaseNotes.value = when (val result = github.latestRelease()) {
                is ApiResult.Success -> ReleaseNotesState(
                    loading = false,
                    loaded = true,
                    tag = result.data.tag.ifBlank { result.data.name },
                    body = formatReleaseBody(result.data.body),
                    htmlUrl = result.data.htmlUrl,
                )
                is ApiResult.Error -> ReleaseNotesState(
                    loading = false,
                    loaded = true,
                    failed = true,
                )
            }
        }
    }

    fun loadContributors(force: Boolean = false) {
        if (_contributors.value.loading) return
        if (!force && _contributors.value.people.isNotEmpty()) return
        _contributors.value = _contributors.value.copy(loading = true, failed = false)
        viewModelScope.launch {
            _contributors.value = when (val result = github.contributors()) {
                is ApiResult.Success -> ContributorsState(people = result.data)
                is ApiResult.Error -> ContributorsState(failed = true)
            }
        }
    }

    fun loadSupporters(force: Boolean = false) {
        if (_supporters.value.loading) return
        if (!force && _supporters.value.names.isNotEmpty()) return
        _supporters.value = _supporters.value.copy(loading = true, failed = false)
        viewModelScope.launch {
            _supporters.value = when (val result = kofi.supporters()) {
                is ApiResult.Success -> SupportersState(names = result.data)
                is ApiResult.Error -> SupportersState(failed = true)
            }
        }
    }

    fun buildReport(): String = buildString {
        val version = updates.installedVersion()
        val tasks = downloads.tasks.value
        appendLine("xManager $version")
        appendLine()
        appendLine("Appearance")
        appendLine("  Theme: ${themeMode.value}")
        appendLine("  Dynamic color: ${dynamicColor.value}")
        appendLine("  Accent: ${accent.value}")
        appendLine("  Language: ${language.value}")
        appendLine()
        appendLine("Lists")
        appendLine("  Home sort: ${homeSort.value}")
        appendLine("  Download sort: ${downloadSort.value}")
        appendLine("  Version sort: ${versionSort.value}")
        appendLine()
        appendLine("Downloads")
        appendLine("  Wi-Fi only: ${wifiOnly.value}")
        appendLine("  Tasks: ${tasks.size} (${tasks.count { it.isActive }} active)")
        appendLine()
        appendLine("Updates")
        appendLine("  Launch check: ${launchCheck.value}")
        appendLine("  Notifications: ${updateNotifications.value}")
        appendLine("  Last checked: ${lastCheckedAt.value.takeIf { it > 0L } ?: "never"}")
        appendLine("  Last seen release: ${lastSeenRelease.value.ifBlank { "none" }}")
        appendLine("  Last notified: ${lastNotifiedRelease.value.ifBlank { "none" }}")
        appendLine()
        appendLine("Ads:")
        appendLine("  Banner: ${bannerAds.value}")
        appendLine("  Interstitial and app open: ${interstitialAds.value}")
        appendLine("  Rewarded: ${rewardedAds.value}")
        appendLine("Battery unrestricted: ${unrestricted.value}")
    }

    private fun formatReleaseBody(raw: String): String = formatReleaseNotes(raw)

    private fun readUnrestricted(): Boolean = runCatching {
        val pm = context.getSystemService(Context.POWER_SERVICE) as PowerManager
        pm.isIgnoringBatteryOptimizations(context.packageName)
    }.getOrDefault(false)

    fun reportStatus(status: String?) {
        _status.value = status
    }

    fun consumeStatus() {
        _status.value = null
    }

    data class UpdateState(
        val checking: Boolean = false,
        val checkedAtMillis: Long? = null,
        val lastSeenRelease: String? = null,
        val latestBody: String? = null,
        val latestUrl: String? = null,
        val latestTag: String? = null,
        val latestApkUrl: String? = null,
        val installedVersion: String? = null,
        val message: String? = null,
    )

    data class ReleaseNotesState(
        val loading: Boolean = false,
        val loaded: Boolean = false,
        val tag: String? = null,
        val body: String = "",
        val htmlUrl: String? = null,
        val failed: Boolean = false,
    )

    data class ContributorsState(
        val loading: Boolean = false,
        val people: List<GitHubContributor> = emptyList(),
        val failed: Boolean = false,
    )

    data class SupportersState(
        val loading: Boolean = false,
        val names: List<String> = emptyList(),
        val failed: Boolean = false,
    )

    companion object {
        const val STATUS_CLEARED = "cleared"
        const val STATUS_BACKUP_SAVED = "backup_saved"
        const val STATUS_BACKUP_RESTORED = "backup_restored"
        const val STATUS_BACKUP_FAILED = "backup_failed"
        const val STATUS_REPORT_SAVED = "report_saved"
        const val STATUS_UPDATE_FOUND = "update_found"
        const val STATUS_UP_TO_DATE = "up_to_date"
        const val STATUS_UPDATE_FAILED = "update_failed"
        const val STATUS_URLS_REJECTED = "urls_rejected"
    }
}
