package com.xc3fff0e.xmanager.domain.model

enum class VariantKind {
    STOCK,
    AMOLED,
    STOCK_CLONED,
    AMOLED_CLONED,
    OTHER,
    STANDARD,
}

enum class CatalogueShape {
    XMANAGER,
    XMANAGER_LEGACY,
    UNKNOWN,
}

enum class ReleaseChannel {
    STABLE,
    BETA,
}

data class PatchedVersion(
    val id: String,
    val title: String,
    val versionName: String,
    val versionCode: Int = 0,
    val channel: ReleaseChannel = ReleaseChannel.STABLE,
    val downloadUrl: String = "",
    val mirrorUrl: String? = null,
    val changelog: String? = null,
    val description: String? = null,
    val releasedAt: String? = null,
    val timestampMillis: Long? = null,
    val sizeBytes: Long? = null,
) {
    val urls: List<String>
        get() = buildList {
            if (downloadUrl.isNotBlank()) add(downloadUrl)
            mirrorUrl?.takeIf { it.isNotBlank() && it != downloadUrl }?.let(::add)
        }

    val isTokenUrl: Boolean
        get() = downloadUrl.contains("/token/") || downloadUrl.contains("/download/")

    val isApkUrl: Boolean
        get() = downloadUrl.substringBefore('?').endsWith(".apk", ignoreCase = true)
}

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

    val stableVersions: List<PatchedVersion>
        get() = versions.filter { it.channel == ReleaseChannel.STABLE }

    val betaVersions: List<PatchedVersion>
        get() = versions.filter { it.channel == ReleaseChannel.BETA }

    fun versionsFor(channel: ReleaseChannel): List<PatchedVersion> = when (channel) {
        ReleaseChannel.STABLE -> stableVersions
        ReleaseChannel.BETA -> betaVersions
    }

    val primaryChannel: ReleaseChannel
        get() = latestVersion?.channel ?: ReleaseChannel.BETA
}

data class RemoteMeta(
    val maintenance: Boolean = false,
    val serverVersion: String? = null,
    val appChangelogs: String? = null,
    val rewardedAdsUnitId: String? = null,
    val supporters: String? = null,
    val telegram: String? = null,
    val latestStock: String? = null,
    val latestAmoled: String? = null,
    val latestStockCloned: String? = null,
    val latestAmoledCloned: String? = null,
)

data class Catalogue(
    val apps: List<CatalogueApp>,
    val meta: RemoteMeta = RemoteMeta(),
    val shape: CatalogueShape = CatalogueShape.UNKNOWN,
    val sourceUrl: String? = null,
    val fetchedAtMillis: Long = System.currentTimeMillis(),
    val fromCache: Boolean = false,
    val changelogs: List<String> = emptyList(),
) {
    val isEmpty: Boolean
        get() = apps.isEmpty()

    val fingerprint: Int
        get() {
            var result = 17
            apps.forEach { app ->
                result = 31 * result + app.name.hashCode()
                result = 31 * result + app.packageName.hashCode()
                result = 31 * result + app.variant.ordinal
                app.versions.forEach { version ->
                    result = 31 * result + version.versionName.hashCode()
                    result = 31 * result + version.channel.ordinal
                    result = 31 * result + version.downloadUrl.hashCode()
                    result = 31 * result + (version.changelog?.hashCode() ?: 0)
                }
            }
            return result
        }
}
