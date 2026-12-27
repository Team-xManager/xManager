package com.xc3fff0e.xmanager.data.download

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import com.xc3fff0e.xmanager.core.util.USER_AGENT
import com.xc3fff0e.xmanager.data.settings.SettingsRepository
import com.xc3fff0e.xmanager.domain.model.DownloadStatus
import com.xc3fff0e.xmanager.domain.model.DownloadTask
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import okhttp3.Call
import okhttp3.OkHttpClient
import okhttp3.Request

/**
 * The in-app downloader.
 *
 * One worker takes one queued task at a time and streams it straight to a
 * `.part` file, so the app never depends on Android's DownloadManager and no
 * notification is raised. Pause keeps the bytes already written and cancels
 * the HTTP call; resume asks for `Range: bytes=<n>-` so only the rest comes
 * down. Stop throws the partial file away.
 */
@Singleton
class DownloadManager @Inject constructor(
    @ApplicationContext private val context: Context,
    private val client: OkHttpClient,
    private val store: DownloadStore,
    private val settings: SettingsRepository,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _tasks = MutableStateFlow<List<DownloadTask>>(emptyList())
    val tasks: StateFlow<List<DownloadTask>> = _tasks.asStateFlow()

    /** Live speed of the task that is running right now, in bytes/second. */
    private val _speedBps = MutableStateFlow(0L)
    val speedBps: StateFlow<Long> = _speedBps.asStateFlow()

    /** In-flight HTTP calls, so pause and stop can cut them immediately. */
    private val calls = ConcurrentHashMap<String, Call>()

    /**
     * downloads.json writes, handed to the IO dispatcher. CONFLATED holds only
     * the newest snapshot, so a burst of status changes collapses into one
     * write and the UI thread never waits on the disk.
     */
    private val persistChannel = Channel<List<DownloadTask>>(Channel.CONFLATED)

    init {
        // Anything that was mid-flight when the app died comes back paused,
        // with its partial file kept so the user can resume it.
        _tasks.value = store.load().map { task ->
            when (task.status) {
                DownloadStatus.RUNNING, DownloadStatus.QUEUED -> task.copy(status = DownloadStatus.PAUSED)
                else -> task
            }
        }.map(::reconcile)
        persist()
        // One writer drains the channel on the IO dispatcher, so the saves are
        // serialised without a lock on the caller's thread.
        scope.launch {
            for (snapshot in persistChannel) {
                store.save(snapshot)
            }
        }
        scope.launch { workerLoop() }
    }

    /** The finished APK for a completed task. */
    fun apkFile(task: DownloadTask): File = File(store.downloadDir, safeName(task.fileName))

    private fun partFile(task: DownloadTask): File = File(store.downloadDir, safeName(task.fileName) + ".part")

    /**
     * A file name that stays inside the download folder. Server-supplied names
     * (`Content-Disposition`) must never carry a path or a `..` segment.
     */
    private fun safeName(raw: String): String {
        val base = raw.substringAfterLast('/').substringAfterLast('\\').trim()
        val cleaned = base.filter { it.code >= 32 && it.code != 127 }.trim('.', ' ')
        return if (cleaned.isBlank() || cleaned == "." || cleaned == "..") "download.apk" else cleaned
    }

    /** Drop a task that claims bytes the disk no longer has. */
    private fun reconcile(task: DownloadTask): DownloadTask {
        if (task.status == DownloadStatus.COMPLETED) {
            val file = apkFile(task)
            return if (file.exists()) task else task.copy(
                status = DownloadStatus.FAILED,
                error = "The downloaded file is gone",
                downloadedBytes = 0L,
            )
        }
        val part = partFile(task)
        return if (part.exists()) {
            val onDisk = part.length()
            task.copy(downloadedBytes = onDisk)
        } else {
            task.copy(downloadedBytes = 0L)
        }
    }

    // ---------------------------------------------------------------- queue

    /** Adds a task and starts it. Returns false when it is already there. */
    fun enqueue(task: DownloadTask): Boolean {
        val queued = task.copy(status = DownloadStatus.QUEUED, fileName = safeName(task.fileName))
        val existing = _tasks.value.firstOrNull { it.id == task.id }
        if (existing != null) {
            if (existing.status == DownloadStatus.COMPLETED && apkFile(existing).exists()) return false
            if (existing.status == DownloadStatus.RUNNING || existing.status == DownloadStatus.QUEUED) return false
            // Re-queue the same entry instead of adding a duplicate row.
            _tasks.update { list ->
                list.map { if (it.id == task.id) queued else it }
            }
            persist()
            return true
        }
        _tasks.update { listOf(queued) + it }
        persist()
        return true
    }

    fun pause(id: String) {
        val task = current(id) ?: return
        if (task.status != DownloadStatus.RUNNING && task.status != DownloadStatus.QUEUED) return
        setStatus(id, DownloadStatus.PAUSED)
        calls[id]?.cancel()
    }

    fun resume(id: String) {
        val task = current(id) ?: return
        if (task.status == DownloadStatus.RUNNING || task.status == DownloadStatus.QUEUED) return
        _tasks.update { list ->
            list.map {
                if (it.id == id) it.copy(status = DownloadStatus.QUEUED, error = null) else it
            }
        }
        persist()
    }

    /** Stop: cancel the call and delete the partial file. */
    fun stop(id: String) {
        val task = current(id) ?: return
        // Flip the status first so the worker sees CANCELLED instead of a
        // cancelled call it would report as FAILED.
        setStatus(id, DownloadStatus.CANCELLED)
        calls[id]?.cancel()
        partFile(task).delete()
    }

    /** Remove a row from the list (history cleanup). */
    fun remove(id: String) {
        calls[id]?.cancel()
        val task = current(id) ?: return
        partFile(task).delete()
        if (task.status == DownloadStatus.COMPLETED) apkFile(task).delete()
        _tasks.update { list -> list.filterNot { it.id == id } }
        persist()
    }

    /** Delete finished files and drop them from the list. */
    fun clearFinished() {
        _tasks.value
            .filter {
                it.status == DownloadStatus.COMPLETED ||
                    it.status == DownloadStatus.CANCELLED ||
                    it.status == DownloadStatus.FAILED
            }
            .forEach { remove(it.id) }
    }

    /** True when the active network is Wi-Fi (or anything unmetered). */
    private fun isOnWifi(): Boolean {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            ?: return true
        val caps = cm.getNetworkCapabilities(cm.activeNetwork) ?: return false
        return caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) ||
            caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) ||
            caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED)
    }

    // --------------------------------------------------------------- worker

    private suspend fun workerLoop() {
        while (true) {
            val next = _tasks.value
                .filter { it.status == DownloadStatus.QUEUED }
                .minByOrNull { it.createdAt }
            if (next == null) {
                delay(250)
                continue
            }
            runTask(next.id)
        }
    }

    private fun runTask(id: String) {
        val task = current(id) ?: return
        if (task.status != DownloadStatus.QUEUED) return

        // "Wi-Fi only" in Settings: hold the build back on mobile data rather
        // than burning the user's plan.
        if (settings.wifiOnly.value && !isOnWifi()) {
            _tasks.update { list ->
                list.map {
                    if (it.id == id) {
                        it.copy(
                            status = DownloadStatus.FAILED,
                            error = "Wi-Fi only is on. Connect to Wi-Fi, then try again.",
                        )
                    } else {
                        it
                    }
                }
            }
            persist()
            return
        }

        // Claim the task before anything that can throw, so a pause+resume that
        // lands mid-flight is never mistaken for a failure.
        _tasks.update { list ->
            list.map {
                if (it.id == id) it.copy(status = DownloadStatus.RUNNING, error = null) else it
            }
        }
        if (current(id)?.status != DownloadStatus.RUNNING) return

        // Refuse to start a file the disk cannot hold. Without this the write
        // ran until the volume filled, then failed with a bare IOException.
        if (!hasRoomFor(task)) {
            setStatus(id, DownloadStatus.FAILED, error = "Not enough free space on this device")
            return
        }

        val finalFile = apkFile(task)
        val part = partFile(task)
        val downloadDir = store.downloadDir

        try {
            val onDisk = if (part.exists()) part.length() else 0L

            // The part file already holds every byte the catalogue promised:
            // finish it instead of asking the server for a range past the end.
            if (part.exists() && task.totalBytes > 0L && onDisk == task.totalBytes) {
                if (finalFile.exists()) finalFile.delete()
                if (!part.renameTo(finalFile)) {
                    part.copyTo(finalFile, overwrite = true)
                    part.delete()
                }
                downloadDir.setLastModified(System.currentTimeMillis())
                _tasks.update { list ->
                    list.map {
                        if (it.id == id) {
                            it.copy(
                                status = DownloadStatus.COMPLETED,
                                downloadedBytes = onDisk,
                                totalBytes = onDisk,
                                completedAt = System.currentTimeMillis(),
                                error = null,
                            )
                        } else {
                            it
                        }
                    }
                }
                return
            }

            // Never resume on top of a file the server says is a different size.
            val canResume = task.resumable && onDisk > 0L &&
                (task.totalBytes <= 0L || onDisk < task.totalBytes)

            if (!canResume && part.exists()) part.delete()
            if (finalFile.exists()) finalFile.delete()

            var offset = if (canResume) onDisk else 0L

            fun newCall(off: Long): Call = client.newCall(
                Request.Builder()
                    .url(task.url)
                    .header("User-Agent", USER_AGENT)
                    .apply { if (off > 0L) header("Range", "bytes=$off-") }
                    .build()
            )

            var call = newCall(offset)
            calls[id] = call
            _tasks.update { list ->
                list.map {
                    if (it.id == id) {
                        it.copy(downloadedBytes = offset, error = null)
                    } else {
                        it
                    }
                }
            }
            // A pause that landed before the call was registered could not
            // cancel it, so honour the status here.
            if (current(id)?.status != DownloadStatus.RUNNING) return

            var response = call.execute()
            // 416: the part file is at or past the end of the remote file (its
            // real size was unknown). Drop it and start over once.
            if (response.code == 416 && offset > 0L) {
                response.close()
                part.delete()
                offset = 0L
                call = newCall(0L)
                calls[id] = call
                _tasks.update { list ->
                    list.map {
                        if (it.id == id) it.copy(downloadedBytes = 0L, totalBytes = 0L) else it
                    }
                }
                if (current(id)?.status != DownloadStatus.RUNNING) return
                response = call.execute()
            }

            response.use { res ->
                if (!res.isSuccessful) {
                    throw IOException("The server refused the file (HTTP ${res.code})")
                }
                val body = res.body ?: throw IOException("The server sent no data")

                // A 200 means the Range header was ignored: start from zero.
                var written = offset
                if (offset > 0L && res.code != 206) {
                    written = 0L
                    part.delete()
                }

                val remaining = body.contentLength()
                val total = if (remaining > 0L) written + remaining else task.totalBytes
                _tasks.update { list ->
                    list.map {
                        if (it.id == id) it.copy(totalBytes = total, downloadedBytes = written) else it
                    }
                }

                FileOutputStream(part, written > 0L).use { out ->
                    val source = body.source()
                    val buffer = ByteArray(64 * 1024)

                    var lastTick = System.currentTimeMillis()
                    var lastBytes = written
                    var lastPersist = System.currentTimeMillis()
                    var smoothed = 0L

                    while (true) {
                        // Pause or stop flips the status first, so this is the
                        // single place that ends the loop cleanly.
                        if (current(id)?.status != DownloadStatus.RUNNING) break
                        val read = source.read(buffer)
                        if (read <= 0) break
                        out.write(buffer, 0, read)
                        written += read

                        val now = System.currentTimeMillis()
                        val elapsed = now - lastTick
                        if (elapsed >= TICK_MS) {
                            val delta = written - lastBytes
                            val instant = delta * 1000L / elapsed
                            // Exponential average so the number does not jitter.
                            smoothed = if (smoothed == 0L) instant else (smoothed * 3 + instant) / 4
                            _speedBps.value = smoothed
                            lastTick = now
                            lastBytes = written

                            _tasks.update { list ->
                                list.map {
                                    if (it.id == id) it.copy(downloadedBytes = written) else it
                                }
                            }
                        }
                        if (now - lastPersist >= PERSIST_MS) {
                            lastPersist = now
                            persist()
                        }
                    }
                    out.flush()
                }

                when (current(id)?.status) {
                    DownloadStatus.RUNNING -> {
                        if (total > 0L && written < total) {
                            throw IOException("The download stopped early")
                        }
                        if (!part.renameTo(finalFile)) {
                            part.copyTo(finalFile, overwrite = true)
                            part.delete()
                        }
                        downloadDir.setLastModified(System.currentTimeMillis())
                        _tasks.update { list ->
                            list.map {
                                if (it.id == id) {
                                    it.copy(
                                        status = DownloadStatus.COMPLETED,
                                        downloadedBytes = if (total > 0L) total else written,
                                        totalBytes = if (total > 0L) total else written,
                                        completedAt = System.currentTimeMillis(),
                                        error = null,
                                    )
                                } else {
                                    it
                                }
                            }
                        }
                    }
                    DownloadStatus.CANCELLED -> {
                        // Stop landed after the stream was opened; leave nothing behind.
                        part.delete()
                    }
                    else -> Unit
                }
            }
        } catch (error: IOException) {
            // Pause and stop cancel the call, which lands here as an
            // IOException. A pause+resume that flipped the row back to QUEUED
            // must stay queued, not become FAILED. Only a real failure fails.
            when (current(id)?.status) {
                DownloadStatus.PAUSED,
                DownloadStatus.CANCELLED,
                DownloadStatus.QUEUED -> Unit
                else -> setStatus(
                    id,
                    DownloadStatus.FAILED,
                    error = friendly(error),
                )
            }
        } catch (error: Exception) {
            when (current(id)?.status) {
                DownloadStatus.PAUSED,
                DownloadStatus.CANCELLED,
                DownloadStatus.QUEUED -> Unit
                else -> setStatus(id, DownloadStatus.FAILED, error = friendly(error))
            }
        } finally {
            calls.remove(id)
            _speedBps.value = 0L
            // Whatever happened, the bytes on disk are the truth.
            current(id)?.let { task ->
                when (task.status) {
                    DownloadStatus.PAUSED -> {
                        val onDisk = if (part.exists()) part.length() else 0L
                        _tasks.update { list ->
                            list.map {
                                if (it.id == id) it.copy(downloadedBytes = onDisk) else it
                            }
                        }
                    }
                    DownloadStatus.CANCELLED -> {
                        part.delete()
                        _tasks.update { list ->
                            list.map {
                                if (it.id == id) it.copy(downloadedBytes = 0L) else it
                            }
                        }
                    }
                    else -> Unit
                }
            }
            persist()
        }
    }

    /**
     * True when the download folder can take the rest of this file. A task the
     * server gave no size for is always allowed through, since there is nothing
     * to compare against; the write itself still reports a full disk.
     */
    private fun hasRoomFor(task: DownloadTask): Boolean = runCatching {
        val dir = store.downloadDir
        if (!dir.exists()) dir.mkdirs()
        val remaining = (task.totalBytes - task.downloadedBytes).coerceAtLeast(0L)
        if (remaining <= 0L) return@runCatching true
        val usable = dir.usableSpace
        usable > remaining + FREE_SPACE_MARGIN_BYTES
    }.getOrDefault(true)

    private fun friendly(error: Throwable): String = when (error) {
        is java.net.UnknownHostException -> "No internet connection"
        is java.net.SocketTimeoutException -> "The server took too long to answer"
        else -> error.message ?: "The download failed"
    }

    private fun current(id: String): DownloadTask? = _tasks.value.firstOrNull { it.id == id }

    fun setStatus(id: String, status: DownloadStatus, error: String? = null) {
        _tasks.update { list ->
            list.map { if (it.id == id) it.copy(status = status, error = error) else it }
        }
        persist()
    }

    /**
     * Queue the current list for the IO writer. It runs off the UI thread, and
     * the channel keeps only the latest snapshot, so an older list can never
     * overwrite a newer one.
     */
    private fun persist() {
        persistChannel.trySend(_tasks.value)
    }

    private companion object {
        const val TICK_MS = 120L
        const val PERSIST_MS = 1000L

        /** Keep a little headroom so a full volume never fails mid-write. */
        const val FREE_SPACE_MARGIN_BYTES = 16L * 1024L * 1024L
    }
}
