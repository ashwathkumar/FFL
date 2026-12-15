package com.ashwath.ffl.data.repository

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.time.LocalTime
import javax.inject.Inject
import javax.inject.Singleton

data class DigestSettings(
    val enabled: Boolean = false,
    val hour: Int = 7,
    val minute: Int = 30
) {
    val time: LocalTime get() = LocalTime.of(hour, minute)
}

@Singleton
class SettingsRepository @Inject constructor(
    private val dataStore: DataStore<Preferences>
) {
    private object Keys {
        val DIGEST_ENABLED = booleanPreferencesKey("digest_enabled")
        val DIGEST_HOUR = intPreferencesKey("digest_hour")
        val DIGEST_MINUTE = intPreferencesKey("digest_minute")
    }

    val digest: Flow<DigestSettings> = dataStore.data.map { prefs ->
        DigestSettings(
            enabled = prefs[Keys.DIGEST_ENABLED] == true,
            hour = prefs[Keys.DIGEST_HOUR] ?: 7,
            minute = prefs[Keys.DIGEST_MINUTE] ?: 30
        )
    }

    suspend fun currentDigest(): DigestSettings = digest.first()

    suspend fun setDigestEnabled(enabled: Boolean) {
        dataStore.edit { it[Keys.DIGEST_ENABLED] = enabled }
    }

    suspend fun setDigestTime(hour: Int, minute: Int) {
        dataStore.edit {
            it[Keys.DIGEST_HOUR] = hour
            it[Keys.DIGEST_MINUTE] = minute
        }
    }
}
