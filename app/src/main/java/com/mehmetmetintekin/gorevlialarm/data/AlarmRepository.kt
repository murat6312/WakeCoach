package com.mehmetmetintekin.gorevlialarm.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "wakecoach")

class AlarmRepository(private val context: Context) {

    /** DPS mirror: readable before first unlock; kept in sync by every write below. */
    val directBootCache = DirectBootCache(context)

    private val json = Json { ignoreUnknownKeys = true }

    val alarms: Flow<List<Alarm>> =
        context.dataStore.data.map { prefs -> decodeOrRecover(prefs[KEY_ALARMS]) }

    val onboardingCompleted: Flow<Boolean> =
        context.dataStore.data.map { it[KEY_ONBOARDING] ?: false }

    val isPremium: Flow<Boolean> =
        context.dataStore.data.map { it[KEY_PREMIUM] ?: false }

    suspend fun getAlarms(): List<Alarm> = alarms.first()

    suspend fun getAlarm(id: Int): Alarm? = getAlarms().find { it.id == id }

    suspend fun nextId(): Int = (getAlarms().maxOfOrNull { it.id } ?: 0) + 1

    suspend fun upsert(alarm: Alarm) =
        editAlarms { list -> list.filterNot { it.id == alarm.id } + alarm }

    suspend fun delete(id: Int) =
        editAlarms { list -> list.filterNot { it.id == id } }

    suspend fun setEnabled(id: Int, enabled: Boolean) =
        editAlarms { list -> list.map { if (it.id == id) it.copy(enabled = enabled) else it } }

    suspend fun setOnboardingCompleted() {
        context.dataStore.edit { it[KEY_ONBOARDING] = true }
    }

    private suspend fun editAlarms(transform: (List<Alarm>) -> List<Alarm>) {
        context.dataStore.edit { prefs ->
            val updated = transform(decodeOrRecover(prefs[KEY_ALARMS]))
            prefs[KEY_ALARMS] = json.encodeToString(updated)
            directBootCache.save(updated)
        }
    }

    /**
     * A corrupt primary store must not wipe the user's alarms: fall back to the DPS
     * mirror instead of an empty list. A missing key (fresh install) is genuinely empty.
     */
    private fun decodeOrRecover(raw: String?): List<Alarm> {
        if (raw == null) return emptyList()
        return runCatching { json.decodeFromString<List<Alarm>>(raw) }.getOrNull()
            ?: directBootCache.load()
    }

    companion object {
        private val KEY_ALARMS = stringPreferencesKey("alarms")
        private val KEY_ONBOARDING = booleanPreferencesKey("onboarding_completed")
        private val KEY_PREMIUM = booleanPreferencesKey("premium")
    }
}
