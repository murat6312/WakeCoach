package com.mehmetmetintekin.gorevlialarm.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

// A damaged file must not keep the app from opening: start over with the defaults.
private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(
    name = "wakecoach",
    corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() },
)

/** Small settings that are not needed before the first unlock. Alarms live in [AlarmStore]. */
class AppPrefs(private val context: Context) {

    val onboardingCompleted: Flow<Boolean> =
        context.dataStore.data.map { it[KEY_ONBOARDING] ?: false }

    val isPremium: Flow<Boolean> =
        context.dataStore.data.map { it[KEY_PREMIUM] ?: false }

    suspend fun setOnboardingCompleted() {
        context.dataStore.edit { it[KEY_ONBOARDING] = true }
    }

    private companion object {
        val KEY_ONBOARDING = booleanPreferencesKey("onboarding_completed")
        val KEY_PREMIUM = booleanPreferencesKey("premium")
    }
}
