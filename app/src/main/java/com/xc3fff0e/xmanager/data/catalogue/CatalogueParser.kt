package com.xc3fff0e.xmanager.data.catalogue

import com.xc3fff0e.xmanager.domain.model.Catalogue
import com.xc3fff0e.xmanager.domain.model.CatalogueShape
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject

/** Decodes whichever catalogue shape the backend returned. */
object CatalogueParser {

    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        coerceInputValues = true
    }

    fun parse(body: String, sourceUrl: String? = null): Result<Catalogue> = runCatching {
        val trimmed = body.trimStart('\uFEFF', ' ', '\n', '\r', '\t')
        require(trimmed.isNotEmpty()) { "Empty catalogue response" }

        val element = json.parseToJsonElement(trimmed)
        val catalogue = when (element) {
            is JsonArray -> XManagerCatalogueAdapter.parse(element, sourceUrl)
            is JsonObject -> {
                val looksLegacy = listOf(
                    "Stock_Patched", "Amoled_Patched", "Stock_Cloned_Patched",
                    "Amoled_Cloned_Patched", "Other_Patched",
                ).any { element.containsKey(it) }
                when {
                    looksLegacy -> XManagerLegacyAdapter.parse(element, sourceUrl)
                    // An xManager-style wrapper object: { apps: [...] }
                    element.arrayAny("apps", "catalogue", "data", "items") != null ->
                        XManagerCatalogueAdapter.parse(
                            element.arrayAny("apps", "catalogue", "data", "items")!!,
                            sourceUrl,
                            root = element,
                        )
                    else -> error("Unrecognised catalogue shape")
                }
            }
            else -> error("Unrecognised catalogue shape")
        }

        validate(catalogue)
    }

    private fun validate(catalogue: Catalogue): Catalogue {
        require(catalogue.shape != CatalogueShape.UNKNOWN) { "Unrecognised catalogue shape" }

        val seen = mutableMapOf<String, Int>()
        val cleaned = catalogue.apps.mapNotNull { app ->
            val versions = app.versions
                .filter {
                    // https only: a cleartext link would fail anyway, and
                    // dropping it here keeps a bad catalogue from offering a
                    // build the app cannot securely fetch.
                    CatalogueHosts.isSecure(it.downloadUrl) ||
                        (!it.mirrorUrl.isNullOrBlank() && CatalogueHosts.isSecure(it.mirrorUrl))
                }
                .distinctBy { it.versionName }
            if (versions.isEmpty() || app.name.isBlank()) return@mapNotNull null

            val baseKey = app.packageName.ifBlank { app.name }.lowercase()
            val duplicateIndex = seen.getOrPut(baseKey) { 0 }
            seen[baseKey] = duplicateIndex + 1

            // The download task id is "appId:versionId" and the installer
            // matches packageName against the APK, so both must be unique and
            // real for a duplicate row.
            val uniqueId = if (duplicateIndex == 0) app.id else "${app.id}#$duplicateIndex"
            val uniquePackage = if (duplicateIndex == 0) {
                app.packageName
            } else {
                "${app.packageName.ifBlank { app.id }}.v$duplicateIndex"
            }

            app.copy(
                name = app.name.trim(),
                versions = versions,
                id = uniqueId,
                packageName = uniquePackage,
            )
        }

        require(cleaned.isNotEmpty()) { "Catalogue contains no valid apps" }
        return catalogue.copy(apps = cleaned)
    }
}
