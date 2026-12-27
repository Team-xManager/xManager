package com.xc3fff0e.xmanager.data.catalogue

import android.content.Context
import com.xc3fff0e.xmanager.domain.model.Catalogue
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/**
 * Last good catalogue, kept as the raw response body plus the URL it came from.
 * Storing the body (not the parsed model) means a cached entry always decodes
 * through the same adapter as a fresh one.
 */
@Singleton
class CatalogueCache @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    private val json = Json { ignoreUnknownKeys = true; prettyPrint = false }

    private val cacheFile: File
        get() = File(context.filesDir, FILE_NAME)

    // Called from the catalogue fetcher and from the UI thread on clear, so the
    // read/delete pair is serialised.
    @Synchronized
    fun read(): Catalogue? = runCatching {
        if (!cacheFile.exists()) return null
        val root = json.parseToJsonElement(cacheFile.readText()) as? JsonObject ?: return null
        val body = (root["body"] as? JsonPrimitive)?.content ?: return null
        val url = (root["url"] as? JsonPrimitive)?.content
        CatalogueParser.parse(body, url).getOrNull()?.copy(fromCache = true)
    }.getOrNull()

    @Synchronized
    fun write(body: String, url: String) {
        runCatching {
            val payload = buildJsonObject {
                put("url", url)
                put("savedAt", System.currentTimeMillis())
                put("body", body)
            }
            // Write to a temp file first, so a crash mid-write never leaves a
            // truncated cache the next launch would try to parse.
            val temp = File(context.filesDir, "$FILE_NAME.tmp")
            temp.writeText(json.encodeToString(JsonObject.serializer(), payload))
            if (!temp.renameTo(cacheFile)) {
                cacheFile.delete()
                temp.renameTo(cacheFile)
            }
        }
    }

    @Synchronized
    fun clear() {
        runCatching { if (cacheFile.exists()) cacheFile.delete() }
    }

    private companion object {
        const val FILE_NAME = "catalogue-cache.json"
    }
}
