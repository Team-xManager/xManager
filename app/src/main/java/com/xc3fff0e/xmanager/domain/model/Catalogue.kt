package com.xc3fff0e.xmanager.domain.model

/**
 * Which patched build family a row belongs to.
 *
 * [STANDARD] is what the xManager array format gives us (one app, no variants).
 * The other five mirror the arrays of xManager's legacy flat catalogue.
 */
enum class VariantKind {
    STOCK,
    AMOLED,
    STOCK_CLONED,
    AMOLED_CLONED,
    OTHER,
    STANDARD,
}

/** Which backend JSON shape the catalogue was decoded from. */
enum class CatalogueShape {
    XMANAGER,
    XMANAGER_LEGACY,
    UNKNOWN,
}

/** One downloadable build of an app. */
data class PatchedVersion(
    val id: String,
    val title: String,
    val versionName: String,
    val versionCode: Int = 0,
    val downloadUrl: String = "",
    val mirrorUrl: String? = null,
    val changelog: String? = null,
    val description: String? = null,
    val releasedAt: String? = null,
    val timestampMillis: Long? = null,
    /** Size the catalogue claims, used until the live HEAD answers. */
    val sizeBytes: Long? = null,
) {
    /** Primary link first, then the mirror, blanks dropped. */
    val urls: List<String>
        get() = buildList {
            if (downloadUrl.isNotBlank()) add(downloadUrl)
            mirrorUrl?.takeIf { it.isNotBlank() && it != downloadUrl }?.let(::add)
        }

    /**
     * xManager hands out short-lived `/token/` links that must be resolved to a
     * real file before downloading. Phase 4 uses this to pick the right path.
     */
    val isTokenUrl: Boolean
        get() = downloadUrl.contains("/token/") || downloadUrl.contains("/download/")

    val isApkUrl: Boolean
        get() = downloadUrl.substringBefore('?').endsWith(".apk", ignoreCase = true)
}

/** One catalogue row: an app in one variant, with its builds newest first. */
data class CatalogueApp(
    val id: String,
    val name: String,
    val packageName: String,
    val variant: VariantKind,
    val iconUrl: String? = null,
    val tags: List<String> = emptyList(),
    val versions: List<PatchedVersion> = emptyList(),
) {
    val latestVersion: PatchedVersion?
        get() = versions.firstOrNull()
}

/**
 * Scalar fields from xManager's legacy root object. Everything is optional:
 * an xManager catalogue simply leaves them at their defaults.
 */
data class RemoteMeta(
    val maintenance: Boolean = false,
    val serverVersion: String? = null,
    val appChangelogs: String? = null,
    /** The rewarded ad unit id the catalogue publishes, as 5.9's `Rewarded_Ads`. */
    val rewardedAdsUnitId: String? = null,
    val supporters: String? = null,
    val telegram: String? = null,
    val latestStock: String? = null,
    val latestAmoled: String? = null,
    val latestStockCloned: String? = null,
    val latestAmoledCloned: String? = null,
)

/** A decoded catalogue, ready for the UI. */
data class Catalogue(
    val apps: List<CatalogueApp>,
    val meta: RemoteMeta = RemoteMeta(),
    val shape: CatalogueShape = CatalogueShape.UNKNOWN,
    val sourceUrl: String? = null,
    val fetchedAtMillis: Long = System.currentTimeMillis(),
    val fromCache: Boolean = false,
    /** Legacy `Patched_Changelogs` entries; empty for xManager catalogues. */
    val changelogs: List<String> = emptyList(),
) {
    val isEmpty: Boolean
        get() = apps.isEmpty()

    /** Stable hash of the content, so the UI can skip a redraw on identical data. */
    val fingerprint: Int
        get() {
            var result = 17
            apps.forEach { app ->
                result = 31 * result + app.name.hashCode()
                result = 31 * result + app.packageName.hashCode()
                result = 31 * result + app.variant.ordinal
                app.versions.forEach { version ->
                    result = 31 * result + version.versionName.hashCode()
                    result = 31 * result + version.downloadUrl.hashCode()
                    result = 31 * result + (version.changelog?.hashCode() ?: 0)
                }
            }
            return result
        }
}
