package com.xc3fff0e.xmanager.core.util

import com.xc3fff0e.xmanager.data.settings.SortOrder
import com.xc3fff0e.xmanager.domain.model.CatalogueApp
import com.xc3fff0e.xmanager.domain.model.DownloadTask
import com.xc3fff0e.xmanager.domain.model.PatchedVersion

fun List<CatalogueApp>.sortedForHome(order: SortOrder): List<CatalogueApp> = when (order) {
    SortOrder.NEWEST -> this
    SortOrder.OLDEST -> reversed()
    SortOrder.NAME -> sortedBy { it.name.lowercase() }
    SortOrder.SIZE -> sortedByDescending { app ->
        app.versions.maxOfOrNull { it.sizeBytes ?: 0L } ?: 0L
    }
}

fun List<PatchedVersion>.sortedForVersions(order: SortOrder): List<PatchedVersion> = when (order) {
    SortOrder.NEWEST -> this
    SortOrder.OLDEST -> reversed()
    SortOrder.NAME -> sortedBy { it.versionName.lowercase() }
    SortOrder.SIZE -> sortedByDescending { it.sizeBytes ?: 0L }
}

fun List<DownloadTask>.sortedForDownloads(order: SortOrder): List<DownloadTask> = when (order) {
    SortOrder.NEWEST -> sortedByDescending { it.createdAt }
    SortOrder.OLDEST -> sortedBy { it.createdAt }
    SortOrder.NAME -> sortedBy { it.appName.lowercase() }
    SortOrder.SIZE -> sortedByDescending { maxOf(it.totalBytes, it.downloadedBytes) }
}
