package com.mehmetmetintekin.gorevlialarm.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

// A damaged file must not keep the app from opening: start over with the defaults.
private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(
    name = "wakecoach",
    corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() },
)

enum class ThemeChoice { SYSTEM, LIGHT, DARK }

/** The evening notice: [reminder] is off until asked for, [lead] is minutes before the alarm. */
data class Evening(val reminder: Boolean, val lead: Int, val batteryWarning: Boolean)

/**
 * Small settings that are not needed before the first unlock, and must not be read before it:
 * the store would remember the empty answer. Alarms live in [AlarmStore].
 */
class AppPrefs(private val context: Context) {

    private val json = Json { ignoreUnknownKeys = true; coerceInputValues = true; encodeDefaults = true }

    val onboardingCompleted: Flow<Boolean> = read { it[ONBOARDING] ?: false }
    val isPremium: Flow<Boolean> = read { it[PREMIUM] ?: false }
    val theme: Flow<ThemeChoice> = read { data -> ThemeChoice.entries.find { it.name == data[THEME] } ?: ThemeChoice.SYSTEM }
    val evening: Flow<Evening> = read { Evening(it[BEDTIME] ?: false, it[LEAD] ?: 8 * 60 + 30, it[BATTERY] ?: true) }

    /** What a new alarm starts with; its time, days and label mean nothing. */
    val defaults: Flow<Alarm> = read { data ->
        data[DEFAULTS]?.let { runCatching { json.decodeFromString<Alarm>(it) }.getOrNull() } ?: NEW_ALARM
    }

    suspend fun setOnboardingCompleted() = write { it[ONBOARDING] = true }
    suspend fun setTheme(theme: ThemeChoice) = write { it[THEME] = theme.name }
    suspend fun setDefaults(alarm: Alarm) = write { it[DEFAULTS] = json.encodeToString(alarm) }
    suspend fun setEvening(evening: Evening) = write {
        it[BEDTIME] = evening.reminder
        it[LEAD] = evening.lead
        it[BATTERY] = evening.batteryWarning
    }

    private fun <T> read(value: (Preferences) -> T): Flow<T> = context.dataStore.data.map(value)

    private suspend fun write(change: (androidx.datastore.preferences.core.MutablePreferences) -> Unit) {
        context.dataStore.edit(change)
    }

    companion object {
        val NEW_ALARM = Alarm(id = 0, hour = 7, minute = 0)

        private val ONBOARDING = booleanPreferencesKey("onboarding_completed")
        private val PREMIUM = booleanPreferencesKey("premium")
        private val THEME = stringPreferencesKey("theme")
        private val DEFAULTS = stringPreferencesKey("defaults")
        private val BEDTIME = booleanPreferencesKey("bedtime_reminder")
        private val LEAD = intPreferencesKey("bedtime_lead")
        private val BATTERY = booleanPreferencesKey("battery_warning")
    }
}
