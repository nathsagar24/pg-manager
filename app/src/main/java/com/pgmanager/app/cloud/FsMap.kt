package com.pgmanager.app.cloud

import kotlinx.serialization.KSerializer
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.longOrNull

/** Converts model objects to Firestore maps and back, through kotlinx JSON (pure Kotlin, unit-tested). */
object FsMap {
    val json = Json { ignoreUnknownKeys = true; encodeDefaults = true; coerceInputValues = true }

    fun toAny(e: JsonElement): Any? = when (e) {
        JsonNull -> null
        is JsonPrimitive -> when {
            e.isString -> e.content
            e.booleanOrNull != null -> e.booleanOrNull
            e.longOrNull != null -> e.longOrNull
            else -> e.doubleOrNull
        }
        is JsonArray -> e.map { toAny(it) }
        is JsonObject -> e.mapValues { toAny(it.value) }
    }

    fun fromAny(v: Any?): JsonElement = when (v) {
        null -> JsonNull
        is String -> JsonPrimitive(v)
        is Boolean -> JsonPrimitive(v)
        is Int -> JsonPrimitive(v.toLong())
        is Long -> JsonPrimitive(v)
        is Double -> if (v % 1.0 == 0.0 && kotlin.math.abs(v) < 1e15) JsonPrimitive(v.toLong()) else JsonPrimitive(v)
        is Number -> JsonPrimitive(v.toDouble())
        is List<*> -> JsonArray(v.map { fromAny(it) })
        is Map<*, *> -> JsonObject(v.entries.associate { it.key.toString() to fromAny(it.value) })
        else -> JsonPrimitive(v.toString())
    }

    @Suppress("UNCHECKED_CAST")
    fun <T> encode(ser: KSerializer<T>, value: T): MutableMap<String, Any?> =
        (toAny(json.encodeToJsonElement(ser, value)) as Map<String, Any?>).toMutableMap()

    fun <T> decode(ser: KSerializer<T>, map: Map<String, Any?>): T = json.decodeFromJsonElement(ser, fromAny(map))
}

/** What changed between two lists of entities, by id. */
data class Changes<T>(val upserts: List<T>, val deletes: List<String>) {
    val isEmpty get() = upserts.isEmpty() && deletes.isEmpty()
}

fun <T> diff(old: List<T>, new: List<T>, id: (T) -> String): Changes<T> {
    val before = old.associateBy(id)
    val after = new.associateBy(id)
    return Changes(
        upserts = new.filter { before[id(it)] != it },
        deletes = before.keys.filter { it !in after },
    )
}
