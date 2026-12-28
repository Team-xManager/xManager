package com.xc3fff0e.xmanager.data.download

import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec
import com.xc3fff0e.xmanager.BuildConfig

object LinkSigner {

    private const val TTL_SECONDS = 300L

    private val SECRET: String = BuildConfig.DOWNLOAD_SECRET

    private const val HOST = "download.xmanagerapp.com"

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

    fun targetsHost(url: String): Boolean {
        val trimmed = url.trim()
        val rest = trimmed.substringAfter("://", "")
        if (rest == trimmed) return false
        val host = rest.substringBefore('/').substringBefore('?').substringBefore('#')
        return host.equals(HOST, ignoreCase = true)
    }

    private fun hasSignature(url: String): Boolean =
        url.contains("sig=", ignoreCase = true) && url.contains("exp=", ignoreCase = true)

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
