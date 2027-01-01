package com.xc3fff0e.xmanager.data.download

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import com.xc3fff0e.xmanager.core.util.USER_AGENT
import com.xc3fff0e.xmanager.data.install.ApkInstaller
import com.xc3fff0e.xmanager.data.install.RootShell
import com.xc3fff0e.xmanager.data.settings.InstallMode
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

@Singleton
class DownloadManager @Inject constructor(
    @ApplicationContext private val context: Context,
    private val client: OkHttpClient,
    private val store: DownloadStore,
    private val settings: SettingsRepository,
    private val installer: ApkInstaller,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _tasks = MutableStateFlow<List<DownloadTask>>(emptyList())
    val tasks: StateFlow<List<DownloadTask>> = _tasks.asStateFlow()

    private val _speedBps = MutableStateFlow(0L)
    val speedBps: StateFlow<Long> = _speedBps.asStateFlow()

    private val calls = ConcurrentHashMap<String, Call>()

    private val persistChannel = Channel<List<DownloadTask>>(Channel.CONFLATED)

    init {
        _tasks.value = store.load().map { task ->
            when (task.status) {
                DownloadStatus.RUNNING, DownloadStatus.QUEUED -> task.copy(status = DownloadStatus.PAUSED)
                else -> task
            }
        }.map(::reconcile)
        persist()
        scope.launch {
            for (snapshot in persistChannel) {
                store.save(snapshot)
            }
        }
        scope.launch { workerLoop() }
    }

    fun apkFile(task: DownloadTask): File = File(store.downloadDir, safeName(task.fileName))

    private fun partFile(task: DownloadTask): File = File(store.downloadDir, safeName(task.fileName) + ".part")

    private fun safeName(raw: String): String {
        val base = raw.substringAfterLast('/').substringAfterLast('\\').trim()
        val cleaned = base.filter { it.code >= 32 && it.code != 127 }.trim('.', ' ')
        return if (cleaned.isBlank() || cleaned == "." || cleaned == "..") "download.apk" else cleaned
    }

    private fun reconcile(task: DownloadTask): DownloadTask {
        if (task.status == DownloadStatus.COMPLETED) {
            val file = apkFile(task)
            return if (file.exists()) {
                if (!task.installAsked && !task.selfUpdate) {
                    val mode = settings.installMode.value
                    val owes = when (mode) {
                        InstallMode.AUTO -> RootShell.available()
                        InstallMode.ASK -> true
                        else -> false
                    }
                    if (owes) {
                        markInstallAsked(task.id)
                        val owed = task.copy(installAsked = true)
                        scope.launch { installer.install(owed, file) }
                        owed
                    } else {
                        task
                    }
                } else {
                    task
                }
            } else {
                task.copy(
                    status = DownloadStatus.FAILED,
                    error = "The downloaded file is gone",
                    downloadedBytes = 0L,
                )
            }
        }
        val part = partFile(task)
        return if (part.exists()) {
            val onDisk = part.length()
            task.copy(downloadedBytes = onDisk)
        } else {
            task.copy(downloadedBytes = 0L)
        }
    }

    private fun autoInstallIfOwed(task: DownloadTask) {
        if (task.selfUpdate) return
        if (task.installAsked) return
        val mode = settings.installMode.value
        val owes = when (mode) {
            InstallMode.AUTO -> RootShell.available()
            InstallMode.ASK -> true
            else -> false
        }
        if (!owes) return
        markInstallAsked(task.id)
        scope.launch { installer.install(task, apkFile(task)) }
    }

    private fun markInstallAsked(id: String) {
        _tasks.update { list ->
            list.map { if (it.id == id) it.copy(installAsked = true) else it }
        }
        persist()
    }


    fun enqueue(task: DownloadTask): Boolean {
        val existing = _tasks.value.firstOrNull { it.id == task.id }
        if (existing != null) {
            if (existing.status == DownloadStatus.RUNNING || existing.status == DownloadStatus.QUEUED) return false
            if (existing.status == DownloadStatus.COMPLETED && apkFile(existing).exists()) {
                return enqueueCopy(task)
            }
            val queued = task.copy(status = DownloadStatus.QUEUED, fileName = safeName(task.fileName))
            _tasks.update { list ->
                list.map { if (it.id == task.id) queued else it }
            }
            persist()
            return true
        }
        val queued = task.copy(status = DownloadStatus.QUEUED, fileName = safeName(task.fileName))
        _tasks.update { listOf(queued) + it }
        persist()
        return true
    }

    private fun enqueueCopy(task: DownloadTask): Boolean {
        val base = safeName(task.fileName)
        val takenNames = _tasks.value.map { it.fileName.lowercase() }.toSet()
        val takenIds = _tasks.value.map { it.id }.toSet()
        var index = 1
        var copyName: String
        var copyId: String
        while (true) {
            if (index > MAX_COPIES) return false
            copyName = numbered(base, index)
            copyId = "${task.id}#$index"
            val onDisk = File(store.downloadDir, copyName).exists()
            val inList = copyName.lowercase() in takenNames
            if (!onDisk && !inList && copyId !in takenIds) break
            index++
        }
        val copy = task.copy(
            id = copyId,
            appName = "${task.appName} ($index)",
            fileName = copyName,
            status = DownloadStatus.QUEUED,
            downloadedBytes = 0L,
            error = null,
            installAsked = false,
            createdAt = System.currentTimeMillis(),
            completedAt = null,
        )
        _tasks.update { listOf(copy) + it }
        persist()
        return true
    }

    private fun numbered(name: String, index: Int): String {
        val dot = name.lastIndexOf('.')
        return if (dot > 0) {
            name.substring(0, dot) + " ($index)" + name.substring(dot)
        } else {
            "$name ($index)"
        }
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

    fun stop(id: String) {
        val task = current(id) ?: return
        setStatus(id, DownloadStatus.CANCELLED)
        calls[id]?.cancel()
        partFile(task).delete()
    }

    fun remove(id: String) {
        calls[id]?.cancel()
        val task = current(id) ?: return
        partFile(task).delete()
        if (task.status == DownloadStatus.COMPLETED) apkFile(task).delete()
        _tasks.update { list -> list.filterNot { it.id == id } }
        persist()
    }

    fun clearFinished() {
        _tasks.value
            .filter {
                it.status == DownloadStatus.COMPLETED ||
                    it.status == DownloadStatus.CANCELLED ||
                    it.status == DownloadStatus.FAILED
            }
            .forEach { remove(it.id) }
    }

    private fun isOnWifi(): Boolean {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            ?: return true
        val caps = cm.getNetworkCapabilities(cm.activeNetwork) ?: return false
        return caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) ||
            caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) ||
            caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED)
    }


    private suspend fun workerLoop() {
        while (true) {
            val next = _tasks.value
                .filter { it.status == DownloadStatus.QUEUED }
                .minByOrNull { it.createdAt }
            if (next == null) {
                delay(250)
                continue
            }
            runCatching { runTask(next.id) }.onFailure { error ->
                setStatus(next.id, DownloadStatus.FAILED, error = friendly(error))
                delay(500)
            }
        }
    }

    private fun runTask(id: String) {
        val task = current(id) ?: return
        if (task.status != DownloadStatus.QUEUED) return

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

        _tasks.update { list ->
            list.map {
                if (it.id == id) it.copy(status = DownloadStatus.RUNNING, error = null) else it
            }
        }
        if (current(id)?.status != DownloadStatus.RUNNING) return

        if (!hasRoomFor(task)) {
            setStatus(id, DownloadStatus.FAILED, error = "Not enough free space on this device")
            return
        }

        val finalFile = apkFile(task)
        val part = partFile(task)
        val downloadDir = store.downloadDir

        try {
            val onDisk = if (part.exists()) part.length() else 0L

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
                current(id)?.let(::autoInstallIfOwed)
                return
            }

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
            if (current(id)?.status != DownloadStatus.RUNNING) return

            var response = call.execute()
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
                        current(id)?.let(::autoInstallIfOwed)
                    }
                    DownloadStatus.CANCELLED -> {
                        part.delete()
                    }
                    else -> Unit
                }
            }
        } catch (error: IOException) {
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

    private fun persist() {
        persistChannel.trySend(_tasks.value)
    }

    private companion object {
        const val TICK_MS = 120L
        const val PERSIST_MS = 1000L

        const val MAX_COPIES = 99

        const val FREE_SPACE_MARGIN_BYTES = 16L * 1024L * 1024L
    }
}
