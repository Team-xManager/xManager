package com.xc3fff0e.xmanager.data.download

import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec
import com.xc3fff0e.xmanager.BuildConfig

/**
 * Signs links to the xManager download host.
 *
 * The `xmanager` bucket is no longer readable by anyone who has the URL.
 * Requests to `download.xmanagerapp.com` must carry an expiry and a signature:
 *
 * ```
 * https://download.xmanagerapp.com/<path>?exp=<unix seconds>&sig=<hex>
 *
 * sig = HMAC-SHA256(secret, "<path>|<exp>")
 * ```
 *
 * A link that leaks out of a log or a chat is dead once its expiry passes, so
 * sharing a URL is no longer enough to pull a build.
 */
object LinkSigner {

    /** How long a freshly signed link stays valid. */
    private const val TTL_SECONDS = 300L

    /**
     * Shared secret with the download Worker. It is not written in this file:
     * the build injects it (secrets.properties locally, a repository secret in
     * CI), so the value never sits in git history again. A build made without
     * it cannot sign links, which is visible at once as a 403 from the host.
     */
    private val SECRET: String = BuildConfig.DOWNLOAD_SECRET

    /** The host this signs for, without a scheme. */
    private const val HOST = "download.xmanagerapp.com"

    /**
     * Rewrites [url] into a signed one when it points at the download host.
     * Anything else (GitHub, a mirror, an already-signed link) is returned as
     * given.
     */
    fun sign(url: String, nowSeconds: Long = System.currentTimeMillis() / 1000L): String {
        val trimmed = url.trim()
        if (SECRET.isBlank()) return trimmed
        if (trimmed.isEmpty() || !targetsHost(trimmed) || hasSignature(trimmed)) return trimmed

        val hash = trimmed.indexOf('#')
        val withoutFragment = if (hash >= 0) trimmed.substring(0, hash) else trimmed
        val fragment = if (hash >= 0) trimmed.substring(hash) else ""

        val queryStart = withoutFragment.indexOf('?')
        val base = if (queryStart >= 0) withoutFragment.substring(0, queryStart) else withoutFragment
        val query = if (queryStart >= 0) withoutFragment.substring(queryStart + 1) else ""

        val schemeEnd = base.indexOf("://")
        if (schemeEnd < 0) return trimmed
        val afterScheme = base.substring(schemeEnd + 3)
        val slash = afterScheme.indexOf('/')
        if (slash < 0) return trimmed
        val host = afterScheme.substring(0, slash)
        if (!host.equals(HOST, ignoreCase = true)) return trimmed

        val path = afterScheme.substring(slash)
        if (path == "/" || path.isEmpty()) return trimmed

        val key = decodePath(path)
        val exp = nowSeconds + TTL_SECONDS
        val sig = hmac("$key|$exp")

        val parts = ArrayList<String>()
        if (query.isNotEmpty()) parts.add(query)
        parts.add("exp=$exp")
        parts.add("sig=$sig")
        return "$base?${parts.joinToString("&")}$fragment"
    }

    /** True when [url] is a request that must carry a signature. */
    fun targetsHost(url: String): Boolean {
        val trimmed = url.trim()
        val rest = trimmed.substringAfter("://", "")
        if (rest == trimmed) return false
        val host = rest.substringBefore('/').substringBefore('?').substringBefore('#')
        return host.equals(HOST, ignoreCase = true)
    }

    private fun hasSignature(url: String): Boolean =
        url.contains("sig=", ignoreCase = true) && url.contains("exp=", ignoreCase = true)

    /**
     * The Worker signs the decoded R2 key, so the URL path is decoded the same
     * way: segment by segment, tolerant of a malformed escape.
     */
    private fun decodePath(path: String): String =
        path.trimStart('/').split('/').joinToString("/") { segment ->
            runCatching { java.net.URLDecoder.decode(segment.replace("+", "%2B"), "UTF-8") }
                .getOrDefault(segment)
        }

    private fun hmac(message: String): String {
        val mac = Mac.getInstance("HmacSHA256")
        mac.init(SecretKeySpec(SECRET.toByteArray(Charsets.UTF_8), "HmacSHA256"))
        val out = mac.doFinal(message.toByteArray(Charsets.UTF_8))
        return out.joinToString("") { "%02x".format(it) }
    }
}
