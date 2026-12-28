package com.xc3fff0e.xmanager.core.util

import java.util.Locale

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

fun changelogLines(text: String?): List<String> {
    if (text.isNullOrBlank()) return emptyList()
    return text.split('\n')
        .map { line -> line.trim().trimStart('•', '\u0007', '-', '*', '–', '—').trim() }
        .filter { it.isNotEmpty() }
}

fun versionLabel(versionName: String, fallback: String): String =
    versionName.ifBlank { fallback }

fun formatSpeed(bytesPerSecond: Long): String? {
    if (bytesPerSecond <= 0L) return null
    val size = formatBytes(bytesPerSecond) ?: return null
    return "$size/s"
}

fun formatEta(seconds: Long): String? {
    if (seconds <= 0L) return null
    if (seconds < 60L) return "${seconds}s"
    val minutes = seconds / 60
    val rest = seconds % 60
    if (minutes < 60) return String.format(Locale.US, "%d:%02d", minutes, rest)
    val hours = minutes / 60
    return String.format(Locale.US, "%d:%02d:%02d", hours, minutes % 60, rest)
}
