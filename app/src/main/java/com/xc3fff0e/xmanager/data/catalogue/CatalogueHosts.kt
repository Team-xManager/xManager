package com.xc3fff0e.xmanager.data.catalogue

/**
 * Download links used to point at the bucket's public `r2.dev` host. That host
 * now refuses requests, so any catalogue still carrying it — an older copy on
 * disk, or a mirror that has not been updated yet — is rewritten to the
 * custom domain the bucket is served from.
 */
object CatalogueHosts {

    private const val LEGACY_HOST = "pub-f77ead79d4cf4802b696204df4d7c56c.r2.dev"
    private const val CURRENT_HOST = "download.xmanagerapp.com"

    /** Swaps the retired bucket host for the live one; other links pass through. */
    fun normalize(url: String): String {
        val trimmed = url.trim()
        if (trimmed.isEmpty()) return trimmed
        val legacy = "https://$LEGACY_HOST/"
        return when {
            trimmed.startsWith(legacy, ignoreCase = true) ||
                trimmed.startsWith("http://$LEGACY_HOST/", ignoreCase = true) ->
                "https://" + CURRENT_HOST + trimmed.substring(legacy.length)
            else -> trimmed
        }
    }

    /**
     * True when [url] is a link xManager is willing to download from: https
     * only. The app blocks cleartext traffic, so an `http://` entry would fail
     * anyway — refusing it here keeps a bad catalogue from downgrading a build.
     */
    fun isSecure(url: String): Boolean =
        normalize(url).startsWith("https://", ignoreCase = true)
}
