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

@Singleton
class CatalogueCache @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    private val json = Json { ignoreUnknownKeys = true; prettyPrint = false }

    private val cacheFile: File
        get() = File(context.filesDir, FILE_NAME)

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
