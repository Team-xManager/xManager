package com.xc3fff0e.xmanager.data.download

import com.xc3fff0e.xmanager.core.network.ApiResult
import com.xc3fff0e.xmanager.core.util.USER_AGENT
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import okhttp3.OkHttpClient
import okhttp3.Request

sealed interface ResolvedLink {
    data class File(
        val url: String,
        val fileName: String?,
        val sizeBytes: Long?,
        val resumable: Boolean,
        val etag: String? = null,
    ) : ResolvedLink

    data class WebPage(val url: String) : ResolvedLink

    data class Broken(val message: String) : ResolvedLink
}

@Singleton
class LinkResolver @Inject constructor(
    private val client: OkHttpClient,
) {
    private val io: CoroutineDispatcher = Dispatchers.IO
    private val json = Json { ignoreUnknownKeys = true; isLenient = true }

    suspend fun resolve(url: String): ApiResult<ResolvedLink> = withContext(io) {
        if (url.isBlank()) return@withContext ApiResult.Error("This build has no download link")

        try {
            val head = head(url)
            if (head != null && isJson(head.contentType)) {
                return@withContext resolveToken(url)
            }

            if (head != null && head.isSuccessful) {
                return@withContext ApiResult.Success(head.toResolved(url))
            }

            val probe = probeWithRange(url)
                ?: return@withContext ApiResult.Error(head?.message ?: "The server did not answer")

            if (isJson(probe.contentType)) return@withContext resolveToken(url)
            ApiResult.Success(probe.toResolved(url))
        } catch (error: IOException) {
            ApiResult.Error("Could not reach the download server", error)
        } catch (error: Exception) {
            ApiResult.Error(error.message ?: "Could not check this link", error)
        }
    }

    private fun resolveToken(tokenUrl: String): ApiResult<ResolvedLink> {
        val request = Request.Builder()
            .url(tokenUrl)
            .header("Accept", "application/json")
            .header("User-Agent", USER_AGENT)
            .build()

        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                return ApiResult.Error("The download token was refused (HTTP ${response.code})")
            }
            val body = response.body?.string().orEmpty()
            if (body.isBlank()) return ApiResult.Error("The server sent an empty token response")

            val parsed = runCatching { json.parseToJsonElement(body) as? JsonObject }.getOrNull()
                ?: return ApiResult.Error("The token response could not be read")

            val fileUrl = (parsed["downloadUrl"] as? JsonPrimitive)?.contentOrNull?.trim().orEmpty()
            if (fileUrl.isBlank()) {
                val reason = (parsed["error"] as? JsonPrimitive)?.contentOrNull
                return ApiResult.Error(reason ?: "The token response had no download link")
            }
            if (!fileUrl.startsWith("https://", true)) {
                return ApiResult.Error("The token response had an insecure download link")
            }

            val head = head(fileUrl)
            if (head == null || !head.isSuccessful) {
                return ApiResult.Error(head?.message ?: "The file link did not answer")
            }
            return ApiResult.Success(head.toResolved(fileUrl))
        }
    }

    private fun head(url: String): HeadInfo? {
        val request = Request.Builder()
            .url(url)
            .head()
            .header("User-Agent", USER_AGENT)
            .build()
        return runCatching {
            client.newCall(request).execute().use { response ->
                HeadInfo(
                    isSuccessful = response.isSuccessful,
                    code = response.code,
                    contentType = response.header("Content-Type"),
                    contentLength = response.header("Content-Length")?.toLongOrNull(),
                    fileName = fileNameOf(response.header("Content-Disposition"), url),
                    acceptsRanges = response.header("Accept-Ranges")?.contains("bytes", true) == true,
                    etag = response.header("ETag"),
                    message = if (response.isSuccessful) null else "HTTP ${response.code}",
                )
            }
        }.getOrNull()
    }

    private fun probeWithRange(url: String): HeadInfo? {
        val request = Request.Builder()
            .url(url)
            .header("Range", "bytes=0-0")
            .header("User-Agent", USER_AGENT)
            .build()
        return runCatching {
            client.newCall(request).execute().use { response ->
                val total = response.header("Content-Range")
                    ?.substringAfterLast('/', "")
                    ?.toLongOrNull()
                val length = response.header("Content-Length")?.toLongOrNull()
                HeadInfo(
                    isSuccessful = response.isSuccessful,
                    code = response.code,
                    contentType = response.header("Content-Type"),
                    contentLength = total ?: length?.takeIf { response.code != 206 },
                    fileName = fileNameOf(response.header("Content-Disposition"), url),
                    acceptsRanges = response.code == 206,
                    etag = response.header("ETag"),
                    message = if (response.isSuccessful) null else "HTTP ${response.code}",
                )
            }
        }.getOrNull()
    }

    private fun isJson(contentType: String?): Boolean =
        contentType?.contains("json", ignoreCase = true) == true

    private fun HeadInfo.toResolved(url: String): ResolvedLink {
        val looksLikeFile = fileName != null || isApk(url) || contentLength != null
        return if (looksLikeFile && !isWebPage(contentType)) {
            ResolvedLink.File(
                url = url,
                fileName = fileName ?: decodedSegment(url),
                sizeBytes = contentLength?.takeIf { it > 0 },
                resumable = acceptsRanges,
                etag = etag,
            )
        } else {
            ResolvedLink.WebPage(url)
        }
    }

    private fun isApk(url: String): Boolean =
        url.substringBefore('?').endsWith(".apk", ignoreCase = true)

    private fun isWebPage(contentType: String?): Boolean =
        contentType?.contains("text/html", ignoreCase = true) == true

    private data class HeadInfo(
        val isSuccessful: Boolean,
        val code: Int,
        val contentType: String?,
        val contentLength: Long?,
        val fileName: String?,
        val acceptsRanges: Boolean,
        val message: String?,
        val etag: String? = null,
    )

    private companion object {

        fun fileNameOf(disposition: String?, url: String): String? {
            val raw = disposition ?: return null
            val star = Regex("""filename\*\s*=\s*(?:UTF-8'')?([^;]+)""", RegexOption.IGNORE_CASE)
                .find(raw)?.groupValues?.getOrNull(1)
            val plain = Regex("""filename\s*=\s*"([^"]+)"""", RegexOption.IGNORE_CASE)
                .find(raw)?.groupValues?.getOrNull(1)
                ?: Regex("""filename\s*=\s*([^;]+)""", RegexOption.IGNORE_CASE)
                    .find(raw)?.groupValues?.getOrNull(1)
            val picked = (star ?: plain)?.trim()?.trim('"')?.trim()
            if (!picked.isNullOrBlank()) return decodeName(picked)
            return decodeName(url.substringBefore('?').substringAfterLast('/'))
        }

        fun decodedSegment(url: String): String? {
            val raw = url.substringBefore('?').substringAfterLast('/')
            if (raw.isBlank()) return null
            return decodeName(raw)
        }

        fun decodeName(raw: String): String? {
            val decoded = runCatching {
                java.net.URLDecoder.decode(raw.replace("+", "%2B"), "UTF-8")
            }.getOrDefault(raw)
            val base = decoded.substringAfterLast('/').substringAfterLast('\\').trim()
            val cleaned = base.filter { it.code >= 32 && it.code != 127 }.trim('.', ' ')
            return cleaned.takeIf { it.isNotBlank() && it != "." && it != ".." }
        }
    }
}
