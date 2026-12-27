package com.xc3fff0e.xmanager.data.download

import android.content.Context
import com.xc3fff0e.xmanager.domain.model.DownloadTask
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.serialization.json.Json

/**
 * The download list, saved as one small JSON file next to the APKs.
 *
 * It is written on every status change and on a slow tick during a download,
 * so a task that was mid-flight when the app died still shows its progress on
 * the next launch instead of starting from zero.
 */
@Singleton
class DownloadStore @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    private val file: File
        get() = File(context.filesDir, "downloads.json")

    /**
     * Folder that holds both the finished APKs and the `.part` files. The
     * folder is created by whoever writes into it (the download worker checks
     * for room first). It is deliberately not created here: this getter runs on
     * the UI thread, and a disk check on every call is not free.
     */
    val downloadDir: File
        get() = File(context.filesDir, "downloads")

    // Persist is called from the UI thread and from the download worker, so
    // the read/write pair must not run at the same time.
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
