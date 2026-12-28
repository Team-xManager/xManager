package com.xc3fff0e.xmanager.domain.model

import kotlinx.serialization.Serializable

@Serializable
enum class DownloadStatus {
    QUEUED,

    RUNNING,

    PAUSED,

    COMPLETED,

    CANCELLED,

    FAILED,
}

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
    val selfUpdate: Boolean = false,
    val installAsked: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
    val completedAt: Long? = null,
) {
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
