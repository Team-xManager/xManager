package com.xc3fff0e.xmanager.data.kofi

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
import kotlinx.serialization.json.JsonPrimitive
import okhttp3.OkHttpClient
import okhttp3.Request

@Singleton
class KoFiRepository @Inject constructor(
    private val client: OkHttpClient,
) {
    private val io: CoroutineDispatcher = Dispatchers.IO

    suspend fun supporters(): ApiResult<List<String>> = withContext(io) {
        val roster = fetchRoster()
        if (roster is ApiResult.Success && roster.data.isNotEmpty()) {
            return@withContext roster
        }
        fromFeed()
    }

    private suspend fun fetchRoster(): ApiResult<List<String>> = withContext(io) {
        val body = runCatching {
            val request = Request.Builder()
                .url(ROSTER_URL)
                .header("Accept", "application/json")
                .header("User-Agent", USER_AGENT)
                .build()
            client.newCall(request).execute().use { response ->
                if (response.isSuccessful) response.body?.string().orEmpty() else ""
            }
        }.getOrDefault("")
        if (body.isBlank()) return@withContext ApiResult.Error("No hosted roster")
        val names = runCatching { parseRoster(body) }.getOrDefault(emptyList())
        if (names.isEmpty()) ApiResult.Error("Hosted roster was empty")
        else ApiResult.Success(names)
    }

    private fun parseRoster(body: String): List<String> {
        val element = json.parseToJsonElement(body.trimStart('\uFEFF', ' ', '\n', '\r', '\t'))
        val array: JsonArray = when (element) {
            is JsonArray -> element
            is JsonObject -> (element["names"] ?: element["supporters"]) as? JsonArray ?: JsonArray(emptyList())
            else -> JsonArray(emptyList())
        }
        val seen = LinkedHashSet<String>()
        for (item in array) {
            val raw = (item as? JsonPrimitive)?.takeIf { it.isString }?.content ?: continue
            val name = raw.trim()
            if (name.isEmpty() || name.length > MAX_NAME || isPlaceholder(name)) continue
            seen.add(name)
        }
        return seen.toList()
    }

    private suspend fun fromFeed(): ApiResult<List<String>> = withContext(io) {
        val seen = LinkedHashSet<String>()
        var page = 0
        while (page < MAX_PAGES) {
            val html = fetchPage(page)
            if (html is ApiResult.Error) {
                if (seen.isEmpty()) return@withContext html
                break
            }
            val names = parseNames((html as ApiResult.Success).data)
            if (names.isEmpty()) break
            val before = seen.size
            seen.addAll(names)
            if (seen.size == before) break
            page++
        }
        if (seen.isEmpty()) ApiResult.Error("Ko-fi returned no supporters")
        else ApiResult.Success(seen.toList())
    }

    private fun fetchPage(page: Int): ApiResult<String> = runCatching {
        val request = Request.Builder()
            .url("$API?buttonId=$BUTTON_ID&pageIndex=$page")
            .header("Accept", "text/html, */*; q=0.01")
            .header("X-Requested-With", "XMLHttpRequest")
            .header("Referer", PROFILE_URL)
            .header("User-Agent", USER_AGENT)
            .build()
        client.newCall(request).execute().use { response ->
            val body = response.body?.string().orEmpty()
            if (response.isSuccessful) ApiResult.Success(body)
            else ApiResult.Error("Ko-fi answered ${response.code}")
        }
    }.getOrElse { ApiResult.Error(it.message ?: "Could not reach Ko-fi", it) }

    private fun parseNames(html: String): List<String> {
        val units = html.split("feeditem-unit").drop(1)
        return units.mapNotNull { unit ->
            val raw = NAME.find(unit)?.groupValues?.getOrNull(1) ?: return@mapNotNull null
            val name = decodeEntities(raw.replace(TAG, "")).trim()
            name.takeIf { it.isNotEmpty() && it.length <= MAX_NAME && !isPlaceholder(it) }
        }
    }

    private fun isPlaceholder(name: String): Boolean =
        PLACEHOLDERS.any { it.equals(name, ignoreCase = true) }

    private fun decodeEntities(input: String): String {
        if ('&' !in input) return input
        val out = StringBuilder(input.length)
        var i = 0
        while (i < input.length) {
            val c = input[i]
            if (c != '&') {
                out.append(c)
                i++
                continue
            }
            val end = input.indexOf(';', i + 1)
            if (end < 0 || end - i > 10) {
                out.append(c)
                i++
                continue
            }
            val body = input.substring(i + 1, end)
            val decoded = when {
                body.startsWith("#x") || body.startsWith("#X") ->
                    body.substring(2).toIntOrNull(16)?.let { code -> code.takeIf { valid(it) }?.let { String(Character.toChars(it)) } }
                body.startsWith("#") ->
                    body.substring(1).toIntOrNull()?.let { code -> code.takeIf { valid(it) }?.let { String(Character.toChars(it)) } }
                else -> NAMED_ENTITIES[body.lowercase()]
            }
            if (decoded == null) {
                out.append(c)
                i++
            } else {
                out.append(decoded)
                i = end + 1
            }
        }
        return out.toString()
    }

    private fun valid(code: Int): Boolean =
        code > 0 && code <= Character.MAX_CODE_POINT && !Character.isISOControl(code)

    companion object {
        const val PROFILE_URL = "https://ko-fi.com/xc3fff0e"

        const val ROSTER_URL = "https://download.xmanagerapp.com/supporters.json"
        private const val API = "https://ko-fi.com/Feed/LoadPageFeed"
        private const val BUTTON_ID = "I3I0IPJ3W"

        private val json = Json {
            ignoreUnknownKeys = true
            isLenient = true
        }

        private const val MAX_PAGES = 30
        private const val MAX_NAME = 48

        private val NAME = Regex("""<name[^>]*feeditem-poster-name[^>]*>(.*?)</name>""", RegexOption.DOT_MATCHES_ALL)
        private val TAG = Regex("""<[^>]+>""")

        private val PLACEHOLDERS = setOf(
            "Somebody", "Someone", "Anonymous", "Supporter", "Ko-fi Supporter", "Kofi Supporter",
            "Deleted User", "Private", "Unknown",
        )

        private val NAMED_ENTITIES = mapOf(
            "amp" to "&",
            "lt" to "<",
            "gt" to ">",
            "quot" to "\"",
            "apos" to "'",
            "nbsp" to " ",
        )
    }
}
