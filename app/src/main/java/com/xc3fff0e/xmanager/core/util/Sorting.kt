package com.xc3fff0e.xmanager.core.util

import com.xc3fff0e.xmanager.data.settings.SortOrder
import com.xc3fff0e.xmanager.domain.model.CatalogueApp
import com.xc3fff0e.xmanager.domain.model.DownloadTask
import com.xc3fff0e.xmanager.domain.model.PatchedVersion

/**
 * Applies the Home sort setting to the catalogue rows.
 *
 * The catalogue arrives newest first, so [SortOrder.NEWEST] keeps the server
 * order untouched and [SortOrder.OLDEST] simply flips it.
 */
fun List<CatalogueApp>.sortedForHome(order: SortOrder): List<CatalogueApp> = when (order) {
    SortOrder.NEWEST -> this
    SortOrder.OLDEST -> reversed()
    SortOrder.NAME -> sortedBy { it.name.lowercase() }
    SortOrder.SIZE -> sortedByDescending { app ->
        app.versions.maxOfOrNull { it.sizeBytes ?: 0L } ?: 0L
    }
}

/**
 * Applies the Version sort setting to one app's builds.
 *
 * Callers that show the Latest / Recent / Older pills must keep the original
 * newest-first list for the tag lookup; this only changes display order.
 */
fun List<PatchedVersion>.sortedForVersions(order: SortOrder): List<PatchedVersion> = when (order) {
    SortOrder.NEWEST -> this
    SortOrder.OLDEST -> reversed()
    SortOrder.NAME -> sortedBy { it.versionName.lowercase() }
    SortOrder.SIZE -> sortedByDescending { it.sizeBytes ?: 0L }
}

/** Applies the Download sort setting to the Now list and the history. */
fun List<DownloadTask>.sortedForDownloads(order: SortOrder): List<DownloadTask> = when (order) {
    SortOrder.NEWEST -> sortedByDescending { it.createdAt }
    SortOrder.OLDEST -> sortedBy { it.createdAt }
    SortOrder.NAME -> sortedBy { it.appName.lowercase() }
    // A running task may still have no size; fall back to the bytes it already
    // has so it does not sink to the bottom of the list.
    SortOrder.SIZE -> sortedByDescending { maxOf(it.totalBytes, it.downloadedBytes) }
}
