package com.xc3fff0e.xmanager.data.github

import com.xc3fff0e.xmanager.core.network.ApiResult
import com.xc3fff0e.xmanager.core.util.USER_AGENT
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.OkHttpClient
import okhttp3.Request

/** One published xManager release on GitHub. */
data class GitHubRelease(
    val tag: String,
    val name: String,
    val publishedAt: String?,
    val body: String,
    val htmlUrl: String?,
    /** Direct link to the release's APK asset, when the release carries one. */
    val apkUrl: String? = null,
)

/** One contributor row from the GitHub contributors API. */
data class GitHubContributor(
    val login: String,
    val avatarUrl: String,
    val contributions: Int,
    val htmlUrl: String?,
)

/**
 * Reads xManager's public GitHub data: the latest release for the Updates
 * section, and everyone who ever committed for the About section.
 */
@Singleton
class GitHubRepository @Inject constructor(
    private val client: OkHttpClient,
) {
    private val io: CoroutineDispatcher = Dispatchers.IO
    private val json = Json { ignoreUnknownKeys = true; isLenient = true }

    suspend fun latestRelease(): ApiResult<GitHubRelease> = withContext(io) {
        val result = get("$API/repos/$OWNER/$REPO/releases/latest")
        when (result) {
            is ApiResult.Error -> result
            is ApiResult.Success -> {
                val parsed = runCatching { parseRelease(result.data) }.getOrNull()
                if (parsed == null) {
                    ApiResult.Error("GitHub returned an unexpected release payload")
                } else {
                    ApiResult.Success(parsed)
                }
            }
        }
    }

    suspend fun contributors(): ApiResult<List<GitHubContributor>> = withContext(io) {
        val result = get("$API/repos/$OWNER/$REPO/contributors?per_page=100")
        when (result) {
            is ApiResult.Error -> result
            is ApiResult.Success -> {
                val parsed = runCatching { parseContributors(result.data) }.getOrNull()
                if (parsed == null) {
                    ApiResult.Error("GitHub returned an unexpected contributors payload")
                } else {
                    ApiResult.Success(parsed)
                }
            }
        }
    }

    private fun get(url: String): ApiResult<String> = runCatching {
        val request = Request.Builder()
            .url(url)
            .header("Accept", "application/vnd.github+json")
            .header("User-Agent", USER_AGENT)
            .build()
        client.newCall(request).execute().use { response ->
            val body = response.body?.string().orEmpty()
            if (response.isSuccessful) ApiResult.Success(body)
            else ApiResult.Error("GitHub answered ${response.code}")
        }
    }.getOrElse { ApiResult.Error(it.message ?: "Could not reach GitHub", it) }

    private fun parseRelease(raw: String): GitHubRelease {
        val obj = json.parseToJsonElement(raw) as? JsonObject ?: error("Unexpected release payload")
        return GitHubRelease(
            tag = obj.str("tag_name").orEmpty(),
            name = obj.str("name") ?: obj.str("tag_name").orEmpty(),
            publishedAt = obj.str("published_at"),
            body = obj.str("body").orEmpty(),
            htmlUrl = obj.str("html_url"),
            apkUrl = firstApkAsset(obj),
        )
    }

    /** The first release asset that is an .apk, so the update can download itself. */
    private fun firstApkAsset(obj: JsonObject): String? {
        val assets = obj["assets"] as? JsonArray ?: return null
        return assets.mapNotNull { element ->
            val asset = element as? JsonObject ?: return@mapNotNull null
            val name = asset.str("name").orEmpty()
            val url = asset.str("browser_download_url") ?: return@mapNotNull null
            url.takeIf { name.endsWith(".apk", ignoreCase = true) }
        }.firstOrNull()
    }

    private fun parseContributors(raw: String): List<GitHubContributor> {
        val array = json.parseToJsonElement(raw) as? JsonArray ?: return emptyList()
        return array.mapNotNull { element ->
            val obj = element as? JsonObject ?: return@mapNotNull null
            val login = obj.str("login") ?: return@mapNotNull null
            val avatar = obj.str("avatar_url") ?: return@mapNotNull null
            GitHubContributor(
                login = login,
                avatarUrl = avatar,
                contributions = obj.str("contributions")?.toIntOrNull() ?: 0,
                htmlUrl = obj.str("html_url"),
            )
        }
    }

    private fun JsonObject.str(key: String): String? {
        val primitive = this[key] as? kotlinx.serialization.json.JsonPrimitive ?: return null
        if (primitive is kotlinx.serialization.json.JsonNull) return null
        // contentOrNull only works on a non-string primitive via jsonPrimitive,
        // and it throws on a JSON object/array value; stay on the safe path.
        return primitive.contentOrNull
    }

    companion object {
        const val OWNER = "Team-xManager"
        const val REPO = "xManager"
        const val RELEASES_URL = "https://github.com/$OWNER/$REPO/releases"
        const val ISSUES_URL = "https://github.com/$OWNER/$REPO/issues"
        private const val API = "https://api.github.com"
    }
}
