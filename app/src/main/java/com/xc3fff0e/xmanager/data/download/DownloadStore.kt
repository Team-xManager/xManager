package com.xc3fff0e.xmanager.data.download

import android.content.Context
import com.xc3fff0e.xmanager.domain.model.DownloadTask
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.serialization.json.Json

@Singleton
class DownloadStore @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    private val file: File
        get() = File(context.filesDir, "downloads.json")

    val downloadDir: File
        get() = File(context.filesDir, "downloads")

    @Synchronized
    fun load(): List<DownloadTask> {
        val raw = runCatching { file.readText() }.getOrNull() ?: return emptyList()
        if (raw.isBlank()) return emptyList()
        return runCatching { json.decodeFromString<List<DownloadTask>>(raw) }
            .getOrDefault(emptyList())
    }

    @Synchronized
    fun save(tasks: List<DownloadTask>) {
        runCatching {
            val temp = File(context.filesDir, "downloads.json.tmp")
            temp.writeText(json.encodeToString(tasks))
            if (!temp.renameTo(file)) {
                file.delete()
                temp.renameTo(file)
            }
        }
    }
}
