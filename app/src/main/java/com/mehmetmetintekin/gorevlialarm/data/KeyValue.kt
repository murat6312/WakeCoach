package com.mehmetmetintekin.gorevlialarm.data

import android.content.Context

/** The little storage the alarm engine needs; a plain map in unit tests. */
interface KeyValue {
    fun get(key: String): String?

    /** Written to disk before it returns; null removes the key. */
    fun put(key: String, value: String?)
}

/**
 * A preferences file in device-protected storage: readable before the first unlock after a
 * restart, when alarms already have to ring.
 */
class DeviceFile(context: Context, name: String) : KeyValue {

    private val prefs = context.createDeviceProtectedStorageContext()
        .getSharedPreferences(name, Context.MODE_PRIVATE)

    override fun get(key: String): String? = prefs.getString(key, null)

    // commit(), not apply(): the process may be killed right after an alarm fires.
    override fun put(key: String, value: String?) {
        prefs.edit().putString(key, value).commit()
    }
}
