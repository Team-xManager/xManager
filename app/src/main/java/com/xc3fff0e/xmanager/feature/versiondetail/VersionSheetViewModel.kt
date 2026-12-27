package com.xc3fff0e.xmanager.feature.versiondetail

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.xc3fff0e.xmanager.core.network.ApiResult
import com.xc3fff0e.xmanager.core.util.changelogLines
import com.xc3fff0e.xmanager.data.ads.AdsManager
import com.xc3fff0e.xmanager.data.catalogue.CatalogueRepository
import com.xc3fff0e.xmanager.data.download.ApkInfo
import com.xc3fff0e.xmanager.data.download.ApkInspector
import com.xc3fff0e.xmanager.data.download.DownloadManager
import com.xc3fff0e.xmanager.data.download.LinkResolver
import com.xc3fff0e.xmanager.data.download.ResolvedLink
import com.xc3fff0e.xmanager.data.settings.SettingsRepository
import com.xc3fff0e.xmanager.data.settings.SortOrder
import com.xc3fff0e.xmanager.domain.model.CatalogueApp
import com.xc3fff0e.xmanager.domain.model.DownloadTask
import com.xc3fff0e.xmanager.domain.model.PatchedVersion
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** What the sheet knows about the link the user is about to download. */
sealed interface LinkState {
    data object Idle : LinkState
    data object Checking : LinkState
    data class Ready(val file: ResolvedLink.File) : LinkState
    data class NeedsBrowser(val url: String) : LinkState
    data class Failed(val message: String) : LinkState
}

data class VersionSheetUiState(
    val app: CatalogueApp? = null,
    val selected: PatchedVersion? = null,
    val link: LinkState = LinkState.Idle,
    /** True while the APK directory is being read for architectures. */
    val inspecting: Boolean = false,
    val apkInfo: ApkInfo? = null,
) {
    val changelog: List<String>
        get() = changelogLines(selected?.changelog)

    val isLoading: Boolean
        get() = app == null

    /** Size to show: the live header wins, the catalogue value is the fallback. */
    val sizeBytes: Long?
        get() = (link as? LinkState.Ready)?.file?.sizeBytes
            ?: apkInfo?.sizeBytes
            ?: selected?.sizeBytes
}

@HiltViewModel
class VersionSheetViewModel @Inject constructor(
    private val savedStateHandle: SavedStateHandle,
    private val catalogue: CatalogueRepository,
    private val linkResolver: LinkResolver,
    private val apkInspector: ApkInspector,
    private val downloads: DownloadManager,
    val ads: AdsManager,
    settings: SettingsRepository,
) : ViewModel() {

    /** Whether the rewarded video plays before a download. */
    val rewardedAds: StateFlow<Boolean> = settings.rewardedAds

    /** How the build list is ordered; the Latest/Recent/Older tags stay true. */
    val versionSort: StateFlow<SortOrder> = settings.versionSort

    private var appId: String = savedStateHandle.get<String>(ARG_APP_ID).orEmpty()

    private val _uiState = MutableStateFlow(VersionSheetUiState())
    val uiState: StateFlow<VersionSheetUiState> = _uiState.asStateFlow()

    /** One in-flight check at a time, so fast tapping cannot race. */
    private var resolveJob: Job? = null

    /**
     * The APK read runs on its own job: cancelling only the link check left the
     * previous build's architectures and hash landing on the newly picked build.
     */
    private var inspectJob: Job? = null

    init {
        if (appId.isNotBlank()) load()
    }

    /** Called by the sheet once it knows which app it is showing. */
    fun open(id: String) {
        if (id == appId && _uiState.value.app != null) return
        appId = id
        _uiState.update { VersionSheetUiState() }
        load()
    }

    fun select(version: PatchedVersion) {
        if (_uiState.value.selected?.id == version.id) return
        // Drop both in-flight reads before switching, so nothing from the old
        // build can write into the new build's state.
        resolveJob?.cancel()
        inspectJob?.cancel()
        _uiState.update {
            it.copy(selected = version, link = LinkState.Idle, apkInfo = null, inspecting = false)
        }
        checkLink(version)
    }

    fun retryLink() {
        _uiState.value.selected?.let(::checkLink)
    }

    /**
     * Hands the checked link to the download queue. Returns false when there is
     * nothing to start yet, so the sheet can leave the button alone.
     */
    fun startDownload(): Boolean {
        val app = _uiState.value.app ?: return false
        val version = _uiState.value.selected ?: return false
        val file = (_uiState.value.link as? LinkState.Ready)?.file ?: return false

        val name = file.fileName?.takeIf { it.isNotBlank() }
            ?: "${app.name.replace(Regex("[^A-Za-z0-9._-]"), "_")}_${version.versionName}.apk"

        val task = DownloadTask(
            id = "${app.id}:${version.id}",
            appId = app.id,
            appName = app.name,
            packageName = app.packageName,
            versionName = version.versionName,
            fileName = name,
            url = file.url,
            iconUrl = app.iconUrl,
            totalBytes = file.sizeBytes ?: _uiState.value.apkInfo?.sizeBytes ?: version.sizeBytes ?: 0L,
            resumable = file.resumable,
        )
        return downloads.enqueue(task)
    }

    private fun load() {
        viewModelScope.launch {
            val app = catalogue.cached()?.apps?.firstOrNull { it.id == appId }
            if (app == null) {
                _uiState.update { it.copy(app = null) }
                return@launch
            }
            val newest = app.latestVersion
            _uiState.update { it.copy(app = app, selected = newest) }
            newest?.let(::checkLink)
        }
    }

    private fun checkLink(version: PatchedVersion) {
        resolveJob?.cancel()
        inspectJob?.cancel()
        resolveJob = viewModelScope.launch {
            _uiState.update { it.copy(link = LinkState.Checking) }
            when (val result = linkResolver.resolve(version.downloadUrl)) {
                is ApiResult.Success -> {
                    val link = when (val resolved = result.data) {
                        is ResolvedLink.File -> LinkState.Ready(resolved)
                        is ResolvedLink.WebPage -> LinkState.NeedsBrowser(resolved.url)
                        is ResolvedLink.Broken -> LinkState.Failed(resolved.message)
                    }
                    _uiState.update { it.copy(link = link) }
                    (link as? LinkState.Ready)?.let { inspect(it.file) }
                }
                is ApiResult.Error -> _uiState.update {
                    it.copy(link = LinkState.Failed(result.message))
                }
            }
        }
    }

    /** Reads architectures and hash out of the APK, only after the link is good. */
    private fun inspect(file: ResolvedLink.File) {
        inspectJob?.cancel()
        inspectJob = viewModelScope.launch {
            _uiState.update { it.copy(inspecting = true) }
            val info = apkInspector.inspect(
                url = file.url,
                knownSize = file.sizeBytes,
                knownEtag = file.etag,
            )
            // The build can change while the read is in flight; keep the old
            // result out of the new build's card.
            val current = (_uiState.value.link as? LinkState.Ready)?.file
            if (current?.url != file.url) return@launch
            _uiState.update { it.copy(inspecting = false, apkInfo = info) }
        }
    }

    companion object {
        const val ARG_APP_ID = "appId"
    }
}
