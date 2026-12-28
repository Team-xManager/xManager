package com.xc3fff0e.xmanager.data.catalogue

object CatalogueHosts {

    private const val LEGACY_HOST = "pub-f77ead79d4cf4802b696204df4d7c56c.r2.dev"
    private const val CURRENT_HOST = "download.xmanagerapp.com"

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

    fun isSecure(url: String): Boolean =
        normalize(url).startsWith("https://", ignoreCase = true)
}
