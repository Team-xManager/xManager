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

/**
 * What a catalogue link actually points at, resolved before anything is
 * downloaded. HYDRV hands out `/token/<id>` links that answer with a small
 * JSON envelope holding a short-lived `downloadUrl`; xManager 5.9 handed out
 * plain APK links. Both end up as a real file URL here.
 */
sealed interface ResolvedLink {
    /** A direct file: size and name come from a HEAD request. */
    data class File(
        val url: String,
        val fileName: String?,
        val sizeBytes: Long?,
        val resumable: Boolean,
        /** Storage ETag; an MD5 when the upload was not multipart. */
        val etag: String? = null,
    ) : ResolvedLink

    /** The link answered, but with a page instead of a file (browser needed). */
    data class WebPage(val url: String) : ResolvedLink

    /** The link is dead or the server refused. */
    data class Broken(val message: String) : ResolvedLink
}

/**
 * Turns a catalogue link into a downloadable file URL, following the token
 * envelope when present. Read-only: it never downloads the body, it only
 * resolves and probes with HEAD, so the version sheet can tell the user what
 * they are about to get before a single byte is written.
 */
@Singleton
class LinkResolver @Inject constructor(
    private val client: OkHttpClient,
) {
    private val io: CoroutineDispatcher = Dispatchers.IO
    private val json = Json { ignoreUnknownKeys = true; isLenient = true }

    suspend fun resolve(url: String): ApiResult<ResolvedLink> = withContext(io) {
        if (url.isBlank()) return@withContext ApiResult.Error("This build has no download link")

        try {
            // A token link answers with JSON, a plain link with the file itself.
            // HEAD first: it is cheap and tells the two apart without a body.
            val head = head(url)
            if (head != null && isJson(head.contentType)) {
                return@withContext resolveToken(url)
            }

            if (head != null && head.isSuccessful) {
                return@withContext ApiResult.Success(head.toResolved(url))
            }

            // HEAD refused or unsupported: fall back to a ranged GET of one byte.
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

    /** GET the token envelope and pull out the short-lived file URL. */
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
            if (!fileUrl.startsWith("http://", true) && !fileUrl.startsWith("https://", true)) {
                return ApiResult.Error("The token response had an invalid download link")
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

    /**
     * Some servers refuse HEAD. One ranged byte is enough to read the headers,
     * and `206` also proves the file can resume later.
     */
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
                    // A 206 with a range carries one byte, not the file size:
                    // only the total from Content-Range may stand in for it.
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

        /** `attachment; filename="BonusTV_v3.3.29.apk"; filename*=UTF-8''...` */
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

        /** `%5BReVanced%20%2B%20xManager%5D` → `[ReVanced + xManager]`. */
        fun decodedSegment(url: String): String? {
            val raw = url.substringBefore('?').substringAfterLast('/')
            if (raw.isBlank()) return null
            return decodeName(raw)
        }

        /**
         * Percent-decodes a server-supplied name and keeps only its base name:
         * a `filename="../../x.apk"` must never become a path. `+` is literal in
         * a URL path and in `filename*`, so it is escaped before decoding.
         */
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
