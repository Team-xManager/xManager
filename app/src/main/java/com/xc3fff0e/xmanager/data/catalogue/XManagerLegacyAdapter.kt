package com.xc3fff0e.xmanager.data.catalogue

import com.xc3fff0e.xmanager.domain.model.Catalogue
import com.xc3fff0e.xmanager.domain.model.CatalogueApp
import com.xc3fff0e.xmanager.domain.model.CatalogueShape
import com.xc3fff0e.xmanager.domain.model.PatchedVersion
import com.xc3fff0e.xmanager.domain.model.RemoteMeta
import com.xc3fff0e.xmanager.domain.model.VariantKind
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject

/**
 * xManager 5.9 flat catalogue shape:
 * `{ Stock_Patched: [{ Title, Link_1, Link_2 }], Amoled_Patched: [...],
 *    Stock_Cloned_Patched: [...], Amoled_Cloned_Patched: [...],
 *    Other_Patched: [{ Title, Description, Link_1, Link_2 }],
 *    Patched_Changelogs: [{ Patched_Changelogs }],
 *    Stock_Patched_Latest, Amoled_Patched_Latest, SCP_Latest, ACP_Latest,
 *    Supporters, Update, App_Changelogs, Server, Rewarded_Ads, Telegram }`
 */
object XManagerLegacyAdapter {

    private const val STOCK_PACKAGE = "com.spotify.music"
    private const val CLONED_PACKAGE = "com.spotify.musix"

    fun parse(
        root: JsonObject,
        sourceUrl: String? = null,
    ): Catalogue {
        val apps = buildList {
            addAll(section(root, "Stock_Patched", VariantKind.STOCK, STOCK_PACKAGE, "Spotify"))
            addAll(section(root, "Amoled_Patched", VariantKind.AMOLED, STOCK_PACKAGE, "Spotify AMOLED"))
            addAll(
                section(
                    root, "Stock_Cloned_Patched", VariantKind.STOCK_CLONED,
                    CLONED_PACKAGE, "Spotify Cloned",
                )
            )
            addAll(
                section(
                    root, "Amoled_Cloned_Patched", VariantKind.AMOLED_CLONED,
                    CLONED_PACKAGE, "Spotify AMOLED Cloned",
                )
            )
            addAll(otherSection(root))
        }

        val meta = RemoteMeta(
            maintenance = root.stringAny("Maintenance", "maintenance")?.let {
                it.equals("true", ignoreCase = true) || it == "1"
            } ?: false,
            serverVersion = root.stringAny("Server", "server"),
            appChangelogs = root.stringAny("App_Changelogs", "app_changelogs"),
            rewardedAdsUnitId = root.stringAny("Rewarded_Ads", "rewarded_ads")?.takeIf { it.isNotBlank() },
            supporters = root.stringAny("Supporters", "supporters"),
            telegram = root.stringAny("Telegram", "telegram"),
            latestStock = root.stringAny("Stock_Patched_Latest"),
            latestAmoled = root.stringAny("Amoled_Patched_Latest"),
            latestStockCloned = root.stringAny("SCP_Latest"),
            latestAmoledCloned = root.stringAny("ACP_Latest"),
        )

        val changelogs = (root.arrayAny("Patched_Changelogs") ?: JsonArray(emptyList()))
            .mapNotNull { element ->
                (element as? JsonObject)?.stringAny("Patched_Changelogs", "changelog", "Changelogs")
            }

        return Catalogue(
            apps = apps,
            meta = meta,
            shape = CatalogueShape.XMANAGER_LEGACY,
            sourceUrl = sourceUrl,
            changelogs = changelogs,
        )
    }

    private fun section(
        root: JsonObject,
        key: String,
        variant: VariantKind,
        packageName: String,
        label: String,
    ): List<CatalogueApp> {
        val items = items(root.arrayAny(key) ?: return emptyList(), variant, packageName, label)
        if (items.isEmpty()) return emptyList()
        return listOf(
            CatalogueApp(
                id = "${packageName}:${variant.name.lowercase()}",
                name = label,
                packageName = packageName,
                variant = variant,
                versions = items,
            )
        )
    }

    /** `Other_Patched` carries a loose mix of tools, so each row is its own app. */
    private fun otherSection(root: JsonObject): List<CatalogueApp> {
        return items(root.arrayAny("Other_Patched") ?: return emptyList(), VariantKind.OTHER, "", "")
            .map { version ->
                val slug = version.title.lowercase()
                    .replace(Regex("[^a-z0-9]+"), ".")
                    .trim('.')
                    .ifBlank { "other" }
                CatalogueApp(
                    id = "other:$slug",
                    name = version.title,
                    packageName = "other.$slug",
                    variant = VariantKind.OTHER,
                    tags = listOfNotNull(version.description?.takeIf { it.isNotBlank() }),
                    versions = listOf(version),
                )
            }
    }

    private fun items(
        array: JsonArray,
        variant: VariantKind,
        packageName: String,
        label: String,
    ): List<PatchedVersion> {
        return array.mapIndexedNotNull { index, element ->
            val obj = element as? JsonObject ?: return@mapIndexedNotNull null
            val title = obj.stringAny("Title", "title", "name") ?: return@mapIndexedNotNull null
            val primary = obj.stringAny("Link_1", "Link_1_Mirror", "link1", "url").orEmpty()
            val mirror = obj.stringAny("Link_2", "Link_2_Mirror", "link2", "mirror")
            if (primary.isBlank() && mirror.isNullOrBlank()) return@mapIndexedNotNull null

            val versionName = Regex("""\d+(\.\d+)+""").find(title)?.value ?: title
            PatchedVersion(
                id = "${packageName.ifBlank { label }}:$title:$index",
                title = title,
                versionName = versionName,
                versionCode = versionName.filter { it.isDigit() }.take(8).toIntOrNull() ?: 0,
                downloadUrl = CatalogueHosts.normalize(primary.ifBlank { mirror.orEmpty() }),
                mirrorUrl = if (primary.isBlank()) null else mirror?.let(CatalogueHosts::normalize),
                description = obj.stringAny("Description", "description"),
                changelog = obj.stringAny("Changelog", "changelog"),
            )
        }.distinctBy { it.title }.sortedByDescending { it.versionCode }
    }
}
