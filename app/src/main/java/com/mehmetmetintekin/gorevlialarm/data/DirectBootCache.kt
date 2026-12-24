package com.mehmetmetintekin.gorevlialarm.data

import android.content.Context
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

/**
 * Write-through mirror of the alarm list in device-protected storage (DPS).
 * DPS is readable BEFORE the user's first unlock after a reboot, so alarms can be
 * re-registered from LOCKED_BOOT_COMPLETED and can ring on the lock screen. The
 * credential-encrypted DataStore in [AlarmRepository] stays the source of truth;
 * this cache also serves as a recovery copy if the primary store gets corrupted.
 */
class DirectBootCache(context: Context) {

    private val prefs = context.createDeviceProtectedStorageContext()
        .getSharedPreferences("wakecoach_dps", Context.MODE_PRIVATE)

    private val json = Json { ignoreUnknownKeys = true }

    fun save(alarms: List<Alarm>) {
        prefs.edit().putString(KEY_ALARMS, json.encodeToString(alarms)).apply()
    }

    fun load(): List<Alarm> =
        prefs.getString(KEY_ALARMS, null)?.let { raw ->
            runCatching { json.decodeFromString<List<Alarm>>(raw) }.getOrNull()
        } ?: emptyList()

    fun get(id: Int): Alarm? = load().find { it.id == id }

    fun setEnabled(id: Int, enabled: Boolean) {
        save(load().map { if (it.id == id) it.copy(enabled = enabled) else it })
    }

    private companion object {
        const val KEY_ALARMS = "alarms"
    }
}
