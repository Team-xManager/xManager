package com.xc3fff0e.xmanager.feature.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.xc3fff0e.xmanager.core.network.ApiResult
import com.xc3fff0e.xmanager.core.util.sortedForHome
import com.xc3fff0e.xmanager.data.catalogue.CatalogueRepository
import com.xc3fff0e.xmanager.data.settings.SettingsRepository
import com.xc3fff0e.xmanager.data.settings.SortOrder
import com.xc3fff0e.xmanager.domain.model.Catalogue
import com.xc3fff0e.xmanager.domain.model.CatalogueApp
import com.xc3fff0e.xmanager.domain.model.ReleaseChannel
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

data class HomeUiState(
    val isLoading: Boolean = false,
    val isRefreshing: Boolean = false,
    val fetchingFirst: Boolean = true,
    val apps: List<CatalogueApp> = emptyList(),
    val channel: ReleaseChannel = ReleaseChannel.STABLE,
    val shape: String = "",
    val error: String? = null,
    val fromCache: Boolean = false,
    val lastLoadedAtMillis: Long = 0L,
) {
    val isEmpty: Boolean
        get() = apps.isEmpty() && !isLoading && !fetchingFirst && error == null

    val channelApps: List<CatalogueApp>
        get() = apps.filter { it.versionsFor(channel).isNotEmpty() }
}

@HiltViewModel
class HomeViewModel @Inject constructor(
    private val repository: CatalogueRepository,
    private val settings: SettingsRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(HomeUiState())
    val uiState: StateFlow<HomeUiState> = _uiState.asStateFlow()

    private var loadedApps: List<CatalogueApp> = emptyList()

    init {
        load(force = false, silent = true)
        viewModelScope.launch {
            settings.homeSort.collect { order ->
                _uiState.update { current -> current.copy(apps = loadedApps.sortedForHome(order)) }
            }
        }
    }

    fun refresh() = load(force = true, silent = false)

    fun selectChannel(channel: ReleaseChannel) {
        if (_uiState.value.channel == channel) return
        _uiState.update { it.copy(channel = channel) }
    }

    fun refreshIfStale() {
        val current = _uiState.value
        if (current.isLoading || current.isRefreshing || current.fetchingFirst) return
        val age = System.currentTimeMillis() - current.lastLoadedAtMillis
        if (age in 0 until AUTO_REFRESH_AFTER_MS) return
        load(force = true, silent = true, quiet = true)
    }

    fun retry() = load(force = true, silent = true)

    private fun load(
        force: Boolean,
        silent: Boolean,
        quiet: Boolean = false,
    ) {
        viewModelScope.launch {
            val firstLoad = loadedApps.isEmpty()
            _uiState.update { current ->
                current.copy(
                    isLoading = current.apps.isEmpty() && !silent,
                    isRefreshing = if (quiet) false else (current.apps.isNotEmpty() || !silent),
                    fetchingFirst = firstLoad,
                    error = null,
                )
            }

            val startedAt = System.currentTimeMillis()
            val result = if (firstLoad) {
                withTimeoutOrNull(FIRST_LOAD_TIMEOUT_MS) { repository.fetch(forceRefresh = force) }
            } else {
                repository.fetch(forceRefresh = force)
            }

            if (firstLoad) {
                val elapsed = System.currentTimeMillis() - startedAt
                if (elapsed < MIN_FIRST_LOAD_MS) delay(MIN_FIRST_LOAD_MS - elapsed)
            }

            when (result) {
                is ApiResult.Success -> applyCatalogue(result.data)
                is ApiResult.Error -> _uiState.update { current ->
                    current.copy(
                        isLoading = false,
                        isRefreshing = false,
                        fetchingFirst = false,
                        error = if (quiet && current.apps.isNotEmpty()) null else result.message,
                    )
                }
                null -> _uiState.update { current ->
                    current.copy(
                        isLoading = false,
                        isRefreshing = false,
                        fetchingFirst = false,
                        error = null,
                    )
                }
            }
        }
    }

    private fun applyCatalogue(catalogue: Catalogue) {
        loadedApps = catalogue.apps
        val order = settings.homeSort.value
        _uiState.update { current ->
            current.copy(
                isLoading = false,
                isRefreshing = false,
                fetchingFirst = false,
                apps = loadedApps.sortedForHome(order),
                shape = catalogue.shape.name,
                error = null,
                fromCache = catalogue.fromCache,
                lastLoadedAtMillis = System.currentTimeMillis(),
            )
        }
    }

    private companion object {
        const val FIRST_LOAD_TIMEOUT_MS = 8_000L

        const val MIN_FIRST_LOAD_MS = 900L

        const val AUTO_REFRESH_AFTER_MS = 60_000L
    }
}
