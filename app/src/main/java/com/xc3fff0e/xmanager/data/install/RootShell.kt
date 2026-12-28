package com.xc3fff0e.xmanager.data.install

import java.util.concurrent.TimeUnit

object RootShell {
    @Volatile
    private var cached: Boolean? = null

    @Volatile
    private var checkedAt: Long = 0L

    fun available(): Boolean {
        val now = System.currentTimeMillis()
        val last = cached
        if (last != null && now - checkedAt < CACHE_MS) return last
        val ok = probe()
        cached = ok
        checkedAt = now
        return ok
    }

    fun invalidate() {
        cached = null
        checkedAt = 0L
    }

    data class Result(val ok: Boolean, val out: String, val err: String)

    fun run(command: String, timeoutSeconds: Long = 60L): Result {
        val process = runCatching {
            ProcessBuilder("su", "-c", command).redirectErrorStream(false).start()
        }.getOrNull() ?: return Result(false, "", "su is not available")

        return runCatching {
            val finished = process.waitFor(timeoutSeconds, TimeUnit.SECONDS)
            if (!finished) {
                process.destroy()
                return Result(false, "", "su timed out")
            }
            Result(
                ok = process.exitValue() == 0,
                out = process.inputStream.bufferedReader().use { it.readText() },
                err = process.errorStream.bufferedReader().use { it.readText() },
            )
        }.getOrElse { error ->
            runCatching { process.destroy() }
            Result(false, "", error.message ?: "su failed")
        }
    }

    private fun probe(): Boolean = runCatching {
        val result = run("id")
        result.ok && result.out.contains("uid=0")
    }.getOrDefault(false)

    private const val CACHE_MS = 30_000L
}
