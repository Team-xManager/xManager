package com.xc3fff0e.xmanager.domain.model

import kotlinx.serialization.Serializable

/** Where a download is in its life. */
@Serializable
enum class DownloadStatus {
    /** Waiting for the single download worker to pick it up. */
    QUEUED,

    /** Bytes are moving right now. */
    RUNNING,

    /** Stopped by the user, partial file kept so it can resume. */
    PAUSED,

    /** Every byte is on disk; the APK is ready to install. */
    COMPLETED,

    /** Stopped by the user and the partial file deleted. */
    CANCELLED,

    /** Something went wrong; [DownloadTask.error] says what. */
    FAILED,
}

/**
 * One APK being downloaded or already downloaded.
 *
 * The file lives at [filePath] once it is complete, and at `filePath + ".part"`
 * while it is still moving. [downloadedBytes] is written to disk with every
 * progress tick so a pause or a killed process can pick up where it stopped.
 */
@Serializable
data class DownloadTask(
    val id: String,
    val appId: String,
    val appName: String,
    val packageName: String,
    val versionName: String,
    val fileName: String,
    val url: String,
    val iconUrl: String? = null,
    val totalBytes: Long = 0L,
    val downloadedBytes: Long = 0L,
    val status: DownloadStatus = DownloadStatus.QUEUED,
    val error: String? = null,
    val resumable: Boolean = true,
    /**
     * True when this task is xManager updating itself. The row then paints the
     * app's own launcher icon instead of the first letter of [appName], which
     * read as a plain "X" tile.
     */
    val selfUpdate: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
    val completedAt: Long? = null,
) {
    /** 0f..1f, or 0f when the server never told us the size. */
    val progress: Float
        get() = if (totalBytes > 0L) {
            (downloadedBytes.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f)
        } else {
            0f
        }

    val isActive: Boolean
        get() = status == DownloadStatus.RUNNING || status == DownloadStatus.QUEUED

    val isFinished: Boolean
        get() = status == DownloadStatus.COMPLETED
}
