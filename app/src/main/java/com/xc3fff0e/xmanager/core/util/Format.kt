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
    val lines = text.replace("\r\n", "\n").replace('\r', '\n')
        .split('\n')
        .map { line ->
            val trimmed = line.trim()
            val marker = trimmed.firstOrNull()
            if (marker == '-' || marker == '*' || marker == '\u2022') {
                val rest = trimmed.drop(1).trimStart()
                if (rest.isEmpty()) "" else "\u2022 $rest"
            } else {
                trimmed
            }
        }
    return lines.dropWhile { it.isEmpty() }.dropLastWhile { it.isEmpty() }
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
