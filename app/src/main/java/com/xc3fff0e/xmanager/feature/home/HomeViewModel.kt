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
    /**
     * True while the very first catalogue fetch is in flight. The list is empty
     * during that window, which used to render the "No catalogue yet" card for
     * a frame or two before the rows arrived.
     */
    val fetchingFirst: Boolean = true,
    val apps: List<CatalogueApp> = emptyList(),
    val shape: String = "",
    val error: String? = null,
    val fromCache: Boolean = false,
    /**
     * When the catalogue last arrived from the network. The home screen keeps a
     * short copy of it, so coming back to the app can tell whether that copy is
     * still fresh enough or whether the catalogue was changed in the meantime.
     */
    val lastLoadedAtMillis: Long = 0L,
) {
    val isEmpty: Boolean
        get() = apps.isEmpty() && !isLoading && !fetchingFirst && error == null
}

@HiltViewModel
class HomeViewModel @Inject constructor(
    private val repository: CatalogueRepository,
    private val settings: SettingsRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(HomeUiState())
    val uiState: StateFlow<HomeUiState> = _uiState.asStateFlow()

    /** Last catalogue received, kept so a sort change can reorder it at once. */
    private var loadedApps: List<CatalogueApp> = emptyList()

    init {
        load(force = false, silent = true)
        // A sort change in Settings must reorder the rows without a refetch.
        viewModelScope.launch {
            settings.homeSort.collect { order ->
                _uiState.update { current -> current.copy(apps = loadedApps.sortedForHome(order)) }
            }
        }
    }

    fun refresh() = load(force = true, silent = false)

    /**
     * Re-reads the catalogue when the app returns to the front, but only if what
     * is on screen is older than [AUTO_REFRESH_AFTER_MS]. Adding a build to the
     * bucket, or editing catalogue.json, then shows up without the user having
     * to press refresh, while a quick trip out and back costs no request.
     */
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
                    // A quiet refresh leaves the rows untouched: no button spinner,
                    // no centred spinner, the list simply swaps when the answer lands.
                    isRefreshing = if (quiet) false else (current.apps.isNotEmpty() || !silent),
                    fetchingFirst = firstLoad,
                    error = null,
                )
            }

            val startedAt = System.currentTimeMillis()
            // A first load that never answers must not spin forever: after this
            // the screen falls back to the empty state the user can retry from.
            val result = if (firstLoad) {
                withTimeoutOrNull(FIRST_LOAD_TIMEOUT_MS) { repository.fetch(forceRefresh = force) }
            } else {
                repository.fetch(forceRefresh = force)
            }

            if (firstLoad) {
                // Hold the spinner for a beat so a very fast fetch does not
                // flash the loading state and vanish.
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
                        // A quiet background refresh has nothing on screen to apologise
                        // for: the rows the user is reading stay put, and the older
                        // copy is still valid, so the error card is not raised.
                        error = if (quiet && current.apps.isNotEmpty()) null else result.message,
                    )
                }
                // Timed out: no catalogue, no error card. The empty state shows
                // and the refresh button is there to try again.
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
        /** Give up waiting for the first catalogue after this long. */
        const val FIRST_LOAD_TIMEOUT_MS = 8_000L

        /** Keep the first-load spinner on screen at least this long. */
        const val MIN_FIRST_LOAD_MS = 900L

        /**
         * How long a catalogue stays fresh enough that returning to the app does
         * not fetch it again. Matches the repository's own fresh window.
         */
        const val AUTO_REFRESH_AFTER_MS = 60_000L
    }
}
