package com.xc3fff0e.xmanager.data.github

import com.xc3fff0e.xmanager.core.network.ApiResult
import com.xc3fff0e.xmanager.core.util.USER_AGENT
import com.xc3fff0e.xmanager.core.util.releaseHtmlToMarkdown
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
            is ApiResult.Error -> {
                // GitHub allows only 60 anonymous API calls an hour per IP, and a
                // shared carrier address burns through them fast. The releases
                // feed is a plain static file with no such limit, so the app still
                // shows the notes instead of a "could not reach GitHub" message.
                val fallback = latestReleaseFromFeed()
                if (fallback != null) ApiResult.Success(fallback) else result
            }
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

    /**
     * Reads the newest release from the public Atom feed. The feed carries the
     * notes as HTML rather than markdown, so the body is converted first.
     */
    private fun latestReleaseFromFeed(): GitHubRelease? {
        val xml = when (val result = get("$WEB/$OWNER/$REPO/releases.atom")) {
            is ApiResult.Success -> result.data
            is ApiResult.Error -> return null
        }
        val parser = runCatching {
            android.util.Xml.newPullParser().apply { setInput(xml.reader()) }
        }.getOrNull() ?: return null

        var tag = ""
        var name = ""
        var updated: String? = null
        var htmlUrl: String? = null
        var body = ""
        var inEntry = false
       
        runCatching {
            var event = parser.eventType
            while (event != org.xmlpull.v1.XmlPullParser.END_DOCUMENT) {
                if (event == org.xmlpull.v1.XmlPullParser.START_TAG) {
                    when (parser.name) {
                        "entry" -> inEntry = true
                        "title" -> if (inEntry) name = parser.nextText()
                        "updated" -> if (inEntry) updated = parser.nextText()
                        "content" -> if (inEntry) body = parser.nextText()
                        "link" -> if (inEntry && parser.getAttributeValue(null, "rel") == "alternate") {
                            htmlUrl = parser.getAttributeValue(null, "href")
                        }
                    }
                    if (inEntry && parser.name == "id" && tag.isEmpty()) {
                        tag = parser.nextText().substringAfterLast('/')
                    }
                } else if (event == org.xmlpull.v1.XmlPullParser.END_TAG && parser.name == "entry") {
                    // The feed lists newest first, so the first entry is enough.
                    return@runCatching
                }
                event = parser.next()
            }
        }

        if (tag.isEmpty() && name.isEmpty()) return null
        val markdown = releaseHtmlToMarkdown(body)
        return GitHubRelease(
            tag = tag,
            name = name.ifBlank { tag },
            publishedAt = updated,
            body = markdown,
            htmlUrl = htmlUrl,
            apkUrl = firstApkLinkIn(markdown),
        )
    }

    /** Finds the release's own APK link inside the feed's notes. */
    private fun firstApkLinkIn(markdown: String): String? =
        Regex("""https?://[^\s)"]+\.apk""").find(markdown)?.value

    suspend fun contributors(): ApiResult<List<GitHubContributor>> = withContext(io) {
        val result = get("$API/repos/$OWNER/$REPO/contributors?per_page=100")
        when (result) {
            is ApiResult.Error -> {
                // Same rate limit as the release call: the anonymous API gives 60
                // calls an hour per IP. GitHub's own contributors page reads the
                // same list from a static JSON file with no such limit, so fall
                // back to it rather than showing an empty dialog.
                val fallback = contributorsFromWeb()
                if (fallback != null) ApiResult.Success(fallback) else result
            }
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

    /**
     * Reads the commit graph from the repository's contributors page instead of
     * the REST API. Each row carries the author's login, avatar and commit
     * count, which is everything the About dialog lists.
     */
    private fun contributorsFromWeb(): List<GitHubContributor>? {
        val raw = when (val result = get("$WEB/$OWNER/$REPO/graphs/contributors-data", xhr = true)) {
            is ApiResult.Success -> result.data
            is ApiResult.Error -> return null
        }
        val parsed = runCatching { parseWebContributors(raw) }.getOrNull() ?: return null
        return parsed.ifEmpty { null }
    }

    private fun parseWebContributors(raw: String): List<GitHubContributor> {
        val array = json.parseToJsonElement(raw) as? JsonArray ?: return emptyList()
        return array.mapNotNull { element ->
            val obj = element as? JsonObject ?: return@mapNotNull null
            val author = obj["author"] as? JsonObject ?: return@mapNotNull null
            val login = author.str("login") ?: return@mapNotNull null
            val avatar = author.str("avatar") ?: return@mapNotNull null
            val path = author.str("path") ?: "/$login"
            GitHubContributor(
                login = login,
                avatarUrl = avatar,
                contributions = obj.str("total")?.toIntOrNull() ?: 0,
                htmlUrl = "$WEB$path",
            )
        }
    }

    private fun get(url: String, xhr: Boolean = false): ApiResult<String> = runCatching {
        val builder = Request.Builder()
            .url(url)
            .header("User-Agent", USER_AGENT)
        if (xhr) {
            builder.header("Accept", "application/json")
            builder.header("X-Requested-With", "XMLHttpRequest")
        } else {
            builder.header("Accept", "application/vnd.github+json")
        }
        val request = builder.build()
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
        private const val WEB = "https://github.com"
    }
}
