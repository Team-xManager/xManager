package com.xc3fff0e.xmanager.core.util

import java.util.Locale

/** `65200003` → `62.2 MB`. Binary units, the way Android shows file sizes. */
fun formatBytes(bytes: Long?): String? {
    if (bytes == null || bytes <= 0L) return null
    if (bytes < 1024) return "$bytes B"
    val units = listOf("KB", "MB", "GB", "TB")
    var value = bytes.toDouble() / 1024
    var unit = 0
    while (value >= 1024 && unit < units.lastIndex) {
        value /= 1024
        unit++
    }
    return if (value >= 100) {
        String.format(Locale.US, "%.0f %s", value, units[unit])
    } else {
        String.format(Locale.US, "%.1f %s", value, units[unit])
    }
}

/**
 * Catalogue changelogs arrive as one blob with a bullet marker in front of
 * every line (`• Works on all accounts…`). Split, strip the marker, drop
 * blanks, so the sheet can render a real list.
 */
fun changelogLines(text: String?): List<String> {
    if (text.isNullOrBlank()) return emptyList()
    return text.split('\n')
        .map { line -> line.trim().trimStart('•', '\u0007', '-', '*', '–', '—').trim() }
        .filter { it.isNotEmpty() }
}

/** Version names are already readable; this only guards the empty case. */
fun versionLabel(versionName: String, fallback: String): String =
    versionName.ifBlank { fallback }

/** `1048576` → `1.0 MB/s`. */
fun formatSpeed(bytesPerSecond: Long): String? {
    if (bytesPerSecond <= 0L) return null
    val size = formatBytes(bytesPerSecond) ?: return null
    return "$size/s"
}

/** `92160` → `1:32`, used for the time left on a download. */
fun formatEta(seconds: Long): String? {
    if (seconds <= 0L) return null
    if (seconds < 60L) return "${seconds}s"
    val minutes = seconds / 60
    val rest = seconds % 60
    if (minutes < 60) return String.format(Locale.US, "%d:%02d", minutes, rest)
    val hours = minutes / 60
    return String.format(Locale.US, "%d:%02d:%02d", hours, minutes % 60, rest)
}
