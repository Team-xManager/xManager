package com.xc3fff0e.xmanager.data.backend

import android.content.Context
import androidx.core.content.edit
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class BackendRepository @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    private val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun candidateUrls(): List<String> {
        val custom = prefs.getString(KEY_CUSTOM_URLS, null)
            .orEmpty()
            .lineSequence()
            .map { it.trim() }
            .filter(::isAcceptable)
            .distinct()
            .toList()
        return custom + DEFAULT_CATALOGUE_URL
    }

    fun defaultUrl(): String = DEFAULT_CATALOGUE_URL

    fun customUrls(): List<String> = prefs.getString(KEY_CUSTOM_URLS, null)
        .orEmpty()
        .lineSequence()
        .map { it.trim() }
        .filter(::isAcceptable)
        .distinct()
        .toList()

    fun setCustomUrls(urls: List<String>): List<String> {
        val kept = urls.map { it.trim() }.filter(::isAcceptable).distinct()
        prefs.edit { putString(KEY_CUSTOM_URLS, kept.joinToString("\n")) }
        return kept
    }

    fun isAcceptable(raw: String): Boolean {
        val url = raw.trim()
        if (!url.startsWith("https://", ignoreCase = true)) return false
        val path = url.substringBefore('?').substringBefore('#').lowercase()
        return path.endsWith(".json")
    }

    companion object {
        const val DEFAULT_CATALOGUE_URL =
            "https://download.xmanagerapp.com/catalogue.json"
        private const val PREFS = "xmanager_backend"
        private const val KEY_CUSTOM_URLS = "custom_urls"
    }
}
