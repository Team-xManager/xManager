package com.xc3fff0e.xmanager.data.catalogue

import com.xc3fff0e.xmanager.core.network.ApiResult
import com.xc3fff0e.xmanager.core.util.USER_AGENT
import com.xc3fff0e.xmanager.data.ads.AdsManager
import com.xc3fff0e.xmanager.data.backend.BackendRepository
import com.xc3fff0e.xmanager.data.settings.SettingsRepository
import com.xc3fff0e.xmanager.domain.model.Catalogue
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request

/**
 * Fetches the catalogue from the first backend that answers, validates it,
 * remembers the raw body, and falls back to the cached copy when the network
 * (or the payload) fails.
 */
@Singleton
class CatalogueRepository @Inject constructor(
    private val client: OkHttpClient,
    private val backends: BackendRepository,
    private val cache: CatalogueCache,
    private val settings: SettingsRepository,
    private val ads: AdsManager,
) {
    @Volatile
    private var lastGood: Catalogue? = null

    private val io: CoroutineDispatcher = Dispatchers.IO

    /** Fresh fetch; falls back to memory, then disk, then an error. */
    suspend fun fetch(forceRefresh: Boolean = false): ApiResult<Catalogue> = withContext(io) {
        if (!forceRefresh) {
            lastGood?.takeIf { System.currentTimeMillis() - it.fetchedAtMillis < FRESH_WINDOW_MS }
                ?.let { return@withContext ApiResult.Success(it) }
        }

        var lastError: String? = null

        for (url in backends.candidateUrls()) {
            when (val attempt = fetchFrom(url)) {
                is ApiResult.Success -> {
                    lastGood = attempt.data
                    return@withContext attempt
                }
                is ApiResult.Error -> lastError = attempt.message
            }
        }

        val cached = lastGood ?: cache.read()
        if (cached != null) {
            lastGood = cached
            return@withContext ApiResult.Success(cached)
        }

        ApiResult.Error(lastError ?: "Could not reach the catalogue server")
    }

    /** The cached copy, if any, without touching the network. */
    suspend fun cached(): Catalogue? = withContext(io) {
        lastGood ?: cache.read()?.also { lastGood = it }
    }

    /** Whatever catalogue is in memory right now, without suspending. */
    fun snapshot(): Catalogue? = lastGood

    fun clearCache() {
        lastGood = null
        cache.clear()
    }

    private fun fetchFrom(url: String): ApiResult<Catalogue> {
        return try {
            val request = Request.Builder()
                .url(url)
                .header("Accept", "application/json")
                .header("Cache-Control", "no-cache")
                .header("User-Agent", USER_AGENT)
                .build()

            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    return ApiResult.Error("Server returned HTTP ${response.code}")
                }
                val body = response.body?.string().orEmpty()
                if (body.isBlank()) return ApiResult.Error("Server sent an empty response")

                CatalogueParser.parse(body, url).fold(
                    onSuccess = { catalogue ->
                        cache.write(body, url)
                        applyRewardedUnit(catalogue)
                        ApiResult.Success(catalogue)
                    },
                    onFailure = { error ->
                        ApiResult.Error(error.message ?: "The catalogue could not be read", error)
                    },
                )
            }
        } catch (error: IOException) {
            ApiResult.Error("No connection to the catalogue server", error)
        } catch (error: Exception) {
            ApiResult.Error(error.message ?: "Unexpected catalogue error", error)
        }
    }

    /**
     * The catalogue may publish its own rewarded ad unit (`Rewarded_Ads` in
     * xManager's legacy format, `rewarded_ads` in xManager's). Applying it here
     * keeps the ads layer free of any catalogue dependency.
     */
    private fun applyRewardedUnit(catalogue: Catalogue) {
        val unit = catalogue.meta.rewardedAdsUnitId?.trim().orEmpty()
        if (unit.isEmpty()) return
        // Only a well-formed AdMob unit is remembered, so a bad catalogue
        // cannot leave a junk value behind in preferences.
        if (!AdsManager.isValidUnitId(unit)) return
        if (unit == settings.adUnitId.value) return
        settings.setAdUnitId(unit)
        ads.setUnitId(unit)
    }

    private companion object {
        const val FRESH_WINDOW_MS = 60_000L
    }
}
