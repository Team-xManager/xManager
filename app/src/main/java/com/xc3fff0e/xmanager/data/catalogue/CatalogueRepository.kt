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

    suspend fun fetch(forceRefresh: Boolean = false): ApiResult<Catalogue> = withContext(io) {
        if (!forceRefresh) {
            lastGood?.takeIf { System.currentTimeMillis() - it.fetchedAtMillis < FRESH_WINDOW_MS }
                ?.let { return@withContext ApiResult.Success(it) }
        }

        var lastError: String? = null

        for (url in backends.candidateUrls()) {
            when (val attempt = fetchFrom(url, bust = forceRefresh)) {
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

    suspend fun cached(): Catalogue? = withContext(io) {
        lastGood ?: cache.read()?.also { lastGood = it }
    }

    fun snapshot(): Catalogue? = lastGood

    fun clearCache() {
        lastGood = null
        cache.clear()
    }

    private fun fetchFrom(url: String, bust: Boolean): ApiResult<Catalogue> {
        return try {
            val target = if (bust) {
                val separator = if (url.contains('?')) '&' else '?'
                "$url${separator}_=${System.currentTimeMillis()}"
            } else {
                url
            }
            val request = Request.Builder()
                .url(target)
                .header("Accept", "application/json")
                .header("Cache-Control", "no-cache, no-store")
                .header("Pragma", "no-cache")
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

    private fun applyRewardedUnit(catalogue: Catalogue) {
        val unit = catalogue.meta.rewardedAdsUnitId?.trim().orEmpty()
        if (unit.isEmpty()) return
        if (!AdsManager.isValidUnitId(unit)) return
        if (unit == settings.adUnitId.value) return
        settings.setAdUnitId(unit)
        ads.setUnitId(unit)
    }

    private companion object {
        const val FRESH_WINDOW_MS = 60_000L
    }
}
