package com.campusconnect.data.database

import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

object JsonSerialization {
    val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    fun encodeStringMap(map: Map<String, String>): String = json.encodeToString(map)

    fun decodeStringMap(raw: String): Map<String, String> =
        runCatching { json.decodeFromString<Map<String, String>>(raw) }.getOrDefault(emptyMap())

    fun encodeStringList(list: List<String>): String = json.encodeToString(list)

    fun decodeStringList(raw: String): List<String> =
        runCatching { json.decodeFromString<List<String>>(raw) }.getOrDefault(emptyList())
}
