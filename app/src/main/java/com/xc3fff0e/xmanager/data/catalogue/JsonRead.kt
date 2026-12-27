package com.xc3fff0e.xmanager.data.catalogue

import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.contentOrNull

/** Small readers shared by both catalogue adapters. */

internal fun JsonObject.string(key: String): String? {
    val raw = (this[key] as? JsonPrimitive)?.contentOrNull ?: return null
    val trimmed = raw.trim()
    return trimmed.ifBlank { null }?.takeUnless { it.equals("null", ignoreCase = true) }
}

internal fun JsonObject.int(key: String): Int? = string(key)?.toIntOrNull()

internal fun JsonObject.long(key: String): Long? =
    string(key)?.let { it.toLongOrNull() ?: it.toDoubleOrNull()?.takeIf { d -> d.isFinite() }?.toLong() }

internal fun JsonObject.obj(key: String): JsonObject? = this[key] as? JsonObject

internal fun JsonObject.array(key: String): JsonArray? = this[key] as? JsonArray

/** Case-insensitive lookup, because the legacy export is not consistent. */
internal fun JsonObject.stringAny(vararg keys: String): String? {
    keys.forEach { key ->
        string(key)?.let { return it }
    }
    val lowered = keys.map { it.lowercase() }
    entries.forEach { (entryKey, value) ->
        if (entryKey.lowercase() in lowered) {
            val raw = (value as? JsonPrimitive)?.contentOrNull?.trim()
            if (!raw.isNullOrBlank() && !raw.equals("null", ignoreCase = true)) return raw
        }
    }
    return null
}

internal fun JsonObject.arrayAny(vararg keys: String): JsonArray? {
    keys.forEach { key -> array(key)?.let { return it } }
    val lowered = keys.map { it.lowercase() }
    entries.forEach { (entryKey, value) ->
        if (entryKey.lowercase() in lowered && value is JsonArray) return value
    }
    return null
}

internal fun JsonObject.bool(key: String): Boolean? = when (string(key)?.lowercase()) {
    "true", "1", "yes", "on" -> true
    "false", "0", "no", "off" -> false
    else -> null
}
