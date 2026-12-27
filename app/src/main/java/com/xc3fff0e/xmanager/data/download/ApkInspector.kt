package com.xc3fff0e.xmanager.data.download

import com.xc3fff0e.xmanager.core.util.USER_AGENT
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request

/** What the sheet can tell the user about one APK before downloading it. */
data class ApkInfo(
    val sizeBytes: Long? = null,
    /** MD5 of the file, taken from the storage ETag when it is one. */
    val md5: String? = null,
    /** Display names such as `ARM64`, `ARM32`, `x86`, `x86_64`, newest first. */
    val architectures: List<String> = emptyList(),
    /** False when the APK carries no `lib/` folder at all. */
    val hasNativeLibs: Boolean = false,
)

/**
 * Reads the architecture list out of an APK without downloading it.
 *
 * An APK is a ZIP file, and a ZIP ends with a central directory that lists
 * every entry name. Two ranged GETs — the last few KB, then the directory —
 * are enough to see which `lib/<abi>/` folders exist. The hash and size come
 * from the storage headers, so nothing is hashed locally.
 */
@Singleton
class ApkInspector @Inject constructor(
    private val client: OkHttpClient,
) {
    private val io: CoroutineDispatcher = Dispatchers.IO

    suspend fun inspect(
        url: String,
        knownSize: Long? = null,
        knownEtag: String? = null,
    ): ApkInfo = withContext(io) {
        val md5 = md5Of(knownEtag)
        val size = knownSize?.takeIf { it > 0 }
            ?: headSize(url)

        if (size == null || size <= 0) {
            return@withContext ApkInfo(sizeBytes = null, md5 = md5)
        }

        val names = runCatching { entryNames(url, size) }.getOrNull().orEmpty()
        val abis = names
            .mapNotNull { name ->
                if (!name.startsWith("lib/")) return@mapNotNull null
                val abi = name.removePrefix("lib/").substringBefore('/')
                if (abi.isBlank() || !name.endsWith(".so")) null else abi
            }
            .distinct()

        ApkInfo(
            sizeBytes = size,
            md5 = md5,
            architectures = orderAbis(abis),
            hasNativeLibs = abis.isNotEmpty(),
        )
    }

    /** The last bytes hold the end-of-central-directory record. */
    private fun entryNames(url: String, size: Long): List<String> {
        val tailLen = minOf(size, TAIL_BYTES)
        val tailStart = size - tailLen
        val tail = range(url, tailStart, size - 1) ?: return emptyList()
        val eocd = findEocd(tail)
        if (eocd < 0) return emptyList()

        var cdSize = readInt(tail, eocd + 12).toLong() and 0xFFFFFFFFL
        var cdOffset = readInt(tail, eocd + 16).toLong() and 0xFFFFFFFFL

        // ZIP64 keeps the real values in a separate record when the 32-bit
        // fields overflow. Large APKs can hit this, so follow the locator.
        if (cdSize == 0xFFFFFFFFL || cdOffset == 0xFFFFFFFFL) {
            val zip64 = zip64Directory(url, tail, eocd)
            if (zip64 != null) {
                cdSize = zip64.first
                cdOffset = zip64.second
            }
        }

        if (cdSize <= 0 || cdOffset <= 0 || cdSize > MAX_DIRECTORY_BYTES) return emptyList()
        // A central directory that does not fit in the file is malformed.
        if (cdOffset + cdSize > size) return emptyList()

        val directory = range(url, cdOffset, cdOffset + cdSize - 1) ?: return emptyList()
        return parseDirectory(directory)
    }

    private fun parseDirectory(directory: ByteArray): List<String> {
        val names = ArrayList<String>(512)
        var i = 0
        while (i + 46 <= directory.size) {
            if (readInt(directory, i) != CENTRAL_DIRECTORY_SIGNATURE) break
            val nameLen = readShort(directory, i + 28)
            val extraLen = readShort(directory, i + 30)
            val commentLen = readShort(directory, i + 32)
            val nameStart = i + 46
            if (nameLen < 0 || nameStart + nameLen > directory.size) break
            names += String(directory, nameStart, nameLen, Charsets.UTF_8)
            i = nameStart + nameLen + extraLen + commentLen
        }
        return names
    }

    private fun zip64Directory(url: String, tail: ByteArray, eocd: Int): Pair<Long, Long>? {
        val locator = eocd - 20
        if (locator < 0 || readInt(tail, locator) != ZIP64_LOCATOR_SIGNATURE) return null
        val recordOffset = readLong(tail, locator + 8)
        if (recordOffset <= 0) return null
        val record = range(url, recordOffset, recordOffset + 55) ?: return null
        if (readInt(record, 0) != ZIP64_EOCD_SIGNATURE) return null
        return readLong(record, 40) to readLong(record, 48)
    }

    private fun headSize(url: String): Long? {
        val request = Request.Builder()
            .url(url)
            .head()
            .header("User-Agent", USER_AGENT)
            .build()
        return runCatching {
            client.newCall(request).execute().use { response ->
                response.header("Content-Length")?.toLongOrNull()
            }
        }.getOrNull()
    }

    private fun range(url: String, start: Long, end: Long): ByteArray? {
        if (end < start) return null
        val request = Request.Builder()
            .url(url)
            .header("Range", "bytes=$start-$end")
            .header("User-Agent", USER_AGENT)
            .build()
        return runCatching {
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return@use null
                // A server that ignores Range answers 200 with the whole APK;
                // only accept that when the range really starts at byte 0.
                if (start > 0L && response.code != 206) return@use null
                val body = response.body ?: return@use null
                // Bounded read: never pull more than the range we asked for.
                val expected = (end - start + 1).coerceAtMost(MAX_READ_BYTES)
                val out = java.io.ByteArrayOutputStream()
                val stream = body.byteStream()
                val buffer = ByteArray(16 * 1024)
                var total = 0L
                while (total < expected) {
                    val want = minOf(buffer.size.toLong(), expected - total).toInt()
                    val read = stream.read(buffer, 0, want)
                    if (read <= 0) break
                    out.write(buffer, 0, read)
                    total += read
                }
                if (total == 0L) null else out.toByteArray()
            }
        }.getOrNull()
    }

    private fun findEocd(tail: ByteArray): Int {
        var i = tail.size - EOCD_MIN_SIZE
        while (i >= 0) {
            if (readInt(tail, i) == EOCD_SIGNATURE) return i
            i--
        }
        return -1
    }

    private fun readInt(bytes: ByteArray, offset: Int): Int {
        if (offset < 0 || offset + 4 > bytes.size) return 0
        return (bytes[offset].toInt() and 0xFF) or
            ((bytes[offset + 1].toInt() and 0xFF) shl 8) or
            ((bytes[offset + 2].toInt() and 0xFF) shl 16) or
            ((bytes[offset + 3].toInt() and 0xFF) shl 24)
    }

    private fun readShort(bytes: ByteArray, offset: Int): Int {
        if (offset < 0 || offset + 2 > bytes.size) return 0
        return (bytes[offset].toInt() and 0xFF) or
            ((bytes[offset + 1].toInt() and 0xFF) shl 8)
    }

    private fun readLong(bytes: ByteArray, offset: Int): Long {
        if (offset < 0 || offset + 8 > bytes.size) return 0
        var value = 0L
        for (i in 7 downTo 0) {
            value = (value shl 8) or (bytes[offset + i].toLong() and 0xFF)
        }
        return value
    }

    private fun md5Of(etag: String?): String? {
        val raw = etag?.trim()?.trim('"')?.lowercase(Locale.US) ?: return null
        // Multipart uploads put a dash in the ETag; those are not a plain MD5.
        if (raw.length != 32 || raw.any { it !in "0123456789abcdef" }) return null
        return raw
    }

    private fun orderAbis(abis: List<String>): List<String> {
        val order = listOf("arm64-v8a", "armeabi-v7a", "armeabi", "x86_64", "x86", "mips", "mips64")
        return abis.sortedBy { abi -> order.indexOf(abi).let { if (it < 0) Int.MAX_VALUE else it } }
            .map(::abiLabel)
            .distinct()
    }

    private fun abiLabel(abi: String): String = when (abi) {
        "arm64-v8a" -> "ARM64"
        "armeabi-v7a", "armeabi" -> "ARM32"
        "x86_64" -> "x86_64"
        "x86" -> "x86"
        "mips", "mips64" -> "MIPS"
        else -> abi
    }

    private companion object {
        const val TAIL_BYTES = 128L * 1024
        const val MAX_DIRECTORY_BYTES = 16L * 1024 * 1024
        const val MAX_READ_BYTES = MAX_DIRECTORY_BYTES + 64L * 1024
        const val EOCD_MIN_SIZE = 22
        const val EOCD_SIGNATURE = 0x06054b50
        const val ZIP64_EOCD_SIGNATURE = 0x06064b50
        const val ZIP64_LOCATOR_SIGNATURE = 0x07064b50
        const val CENTRAL_DIRECTORY_SIGNATURE = 0x02014b50
    }
}
