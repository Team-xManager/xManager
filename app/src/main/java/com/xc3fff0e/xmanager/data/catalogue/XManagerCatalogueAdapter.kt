package com.xc3fff0e.xmanager.data.catalogue

import com.xc3fff0e.xmanager.domain.model.Catalogue
import com.xc3fff0e.xmanager.domain.model.CatalogueApp
import com.xc3fff0e.xmanager.domain.model.CatalogueShape
import com.xc3fff0e.xmanager.domain.model.PatchedVersion
import com.xc3fff0e.xmanager.domain.model.RemoteMeta
import com.xc3fff0e.xmanager.domain.model.ReleaseChannel
import com.xc3fff0e.xmanager.domain.model.VariantKind
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject

object XManagerCatalogueAdapter {

    private fun variantKind(raw: String?): VariantKind = when (raw?.trim()?.uppercase()) {
        "STOCK" -> VariantKind.STOCK
        "AMOLED" -> VariantKind.AMOLED
        "STOCK_CLONED" -> VariantKind.STOCK_CLONED
        "AMOLED_CLONED" -> VariantKind.AMOLED_CLONED
        "OTHER" -> VariantKind.OTHER
        else -> VariantKind.STANDARD
    }

    fun channelKind(raw: String?, url: String): ReleaseChannel = when (raw?.trim()?.uppercase()) {
        "BETA" -> ReleaseChannel.BETA
        "STABLE" -> ReleaseChannel.STABLE
        else -> if (url.substringBefore('?').substringAfter("://", "").substringAfter('/', "")
                .substringBefore('/').equals("beta", ignoreCase = true)
        ) ReleaseChannel.BETA else ReleaseChannel.STABLE
    }

    fun parse(
        array: JsonArray,
        sourceUrl: String? = null,
        root: JsonObject? = null,
    ): Catalogue {
        val apps = array.mapNotNull { element ->
            val obj = element as? JsonObject ?: return@mapNotNull null
            val name = obj.stringAny("name", "app_name", "title") ?: return@mapNotNull null
            val packageName = obj.stringAny("packageName", "package_name", "pkg") ?: ""
            val versions = (obj.arrayAny("versions", "releases", "builds") ?: JsonArray(emptyList()))
                .mapNotNull { versionElement ->
                    val versionObj = versionElement as? JsonObject ?: return@mapNotNull null
                    val url = versionObj.stringAny("url", "link", "download_url", "downloadUrl")
                        ?: return@mapNotNull null
                    val channel = channelKind(
                        versionObj.stringAny("channel", "track", "release_channel"),
                        CatalogueHosts.normalize(url),
                    )
                    val versionName = versionObj.stringAny(
                        "version_name", "versionName", "version", "name",
                    ) ?: url.substringAfterLast('/')
                    PatchedVersion(
                        id = "${packageName.ifBlank { name }}:$versionName:$channel",
                        title = versionName,
                        versionName = versionName,
                        versionCode = versionObj.int("version_code")
                            ?: versionObj.string("version")?.toIntOrNull() ?: 0,
                        channel = channel,
                        downloadUrl = CatalogueHosts.normalize(url),
                        changelog = versionObj.string("changelog"),
                        releasedAt = versionObj.stringAny(
                            "released_at", "release_date", "added_at", "published_at",
                        ),
                        timestampMillis = versionObj.long("timestamp"),
                        sizeBytes = versionObj.long("size_bytes")
                            ?: versionObj.long("size")?.takeIf { it > 0 },
                    )
                }
                .distinctBy { it.channel to it.versionName }
                .sortedWith(
                    compareBy<PatchedVersion> { it.channel.ordinal }
                        .thenByDescending { it.versionCode }
                        .thenByDescending { it.versionName.length }
                        .thenByDescending { it.versionName }
                )

            CatalogueApp(
                id = obj.stringAny("id") ?: packageName.ifBlank { name.lowercase() },
                name = name,
                packageName = packageName,
                variant = variantKind(obj.stringAny("variant")),
                iconUrl = obj.stringAny("icon", "icon_url", "iconUrl"),
                tags = (obj.arrayAny("tags", "categories", "labels") ?: JsonArray(emptyList()))
                    .mapNotNull { (it as? kotlinx.serialization.json.JsonPrimitive)?.content?.trim() }
                    .filter { it.isNotEmpty() },
                versions = versions,
            )
        }.filter { it.versions.isNotEmpty() }

        val meta = root?.let { rootObj ->
            RemoteMeta(
                serverVersion = rootObj.string("server_version"),
                appChangelogs = rootObj.string("app_changelogs"),
                rewardedAdsUnitId = rootObj.string("rewarded_ads")?.takeIf { it.isNotBlank() },
            )
        } ?: RemoteMeta()

        return Catalogue(
            apps = apps,
            meta = meta,
            shape = CatalogueShape.XMANAGER,
            sourceUrl = sourceUrl,
        )
    }
}
