package com.mehmetmetintekin.gorevlialarm.data

import androidx.compose.foundation.lazy.items
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.decodeFromJsonElement
import kotlinx.serialization.json.encodeToJsonElement
import kotlinx.serialization.json.put

/**
 * The alarm list, in one place. It lives in device-protected storage so the same list is read
 * and written before and after the first unlock; [backup] is a second file that takes over
 * when the first one is damaged.
 *
 * Reading is forgiving on purpose: an alarm that cannot be read is dropped alone, and a value
 * this version does not know (a sound that was renamed) becomes the default. A version number
 * is written so a later release can convert older lists.
 */
class AlarmStore(private val main: KeyValue, private val backup: KeyValue) {

    private val json = Json { ignoreUnknownKeys = true; coerceInputValues = true; encodeDefaults = true }

    private val _alarms = MutableStateFlow(
        decode(main.get(KEY_ALARMS)) ?: decode(backup.get(KEY_ALARMS)) ?: emptyList()
    )
    val alarms: StateFlow<List<Alarm>> = _alarms.asStateFlow()

    fun nextId(): Int = (alarms.value.maxOfOrNull { it.id } ?: 0) + 1

    fun get(id: Int): Alarm? = alarms.value.find { it.id == id }

    fun save(alarms: List<Alarm>) {
        val raw = buildJsonObject {
            put("version", VERSION)
            put("alarms", json.encodeToJsonElement(alarms))
        }.toString()
        main.put(KEY_ALARMS, raw)
        backup.put(KEY_ALARMS, raw)
        _alarms.value = alarms
    }

    /** Null when there is no list to be read at all; version 1 was a bare array. */
    private fun decode(raw: String?): List<Alarm>? {
        val root = try {
            json.parseToJsonElement(raw ?: return null)
        } catch (_: SerializationException) {
            return null
        }
        val items = (root as? JsonObject)?.get("alarms") ?: root
        return (items as? JsonArray)?.mapNotNull(::decodeAlarm)
    }

    private fun decodeAlarm(item: JsonElement): Alarm? =
        try {
            json.decodeFromJsonElement<Alarm>(item)
                .takeIf { it.hour in 0..23 && it.minute in 0..59 && it.repeatDays.all { day -> day in 1..7 } }
        } catch (_: IllegalArgumentException) { // SerializationException is one of these
            null
        }

    private companion object {
        const val KEY_ALARMS = "alarms"
        const val VERSION = 2
    }
}
