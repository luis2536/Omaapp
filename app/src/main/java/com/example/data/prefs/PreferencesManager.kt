package com.example.data.prefs

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.model.CaregiverDirectory
import com.example.data.model.DeviceRole
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore(name = "cuidooma_prefs")

data class AppPreferences(
    val deviceRole: DeviceRole = DeviceRole.CAREGIVER,
    val serverUrl: String = "http://100.64.0.10:8080",
    val activeCaregiver: String = CaregiverDirectory.ALL.first { it.name.startsWith("Luis") }.name,
    val geminiApiKey: String = "",
    val alarmSoundEnabled: Boolean = true,
    val voiceAlertsEnabled: Boolean = true,
    val lastSyncMillis: Long = 0L
)

class PreferencesManager(private val context: Context) {

    private object Keys {
        val DEVICE_ROLE = stringPreferencesKey("device_role")
        val SERVER_URL = stringPreferencesKey("server_url")
        val ACTIVE_CAREGIVER = stringPreferencesKey("active_caregiver")
        val GEMINI_API_KEY = stringPreferencesKey("gemini_api_key")
        val ALARM_SOUND = booleanPreferencesKey("alarm_sound")
        val VOICE_ALERTS = booleanPreferencesKey("voice_alerts")
        val LAST_SYNC = longPreferencesKey("last_sync")
    }

    val preferencesFlow: Flow<AppPreferences> = context.dataStore.data.map { prefs ->
        val roleStr = prefs[Keys.DEVICE_ROLE] ?: DeviceRole.CAREGIVER.id
        val role = DeviceRole.entries.firstOrNull { it.id == roleStr } ?: DeviceRole.CAREGIVER
        AppPreferences(
            deviceRole = role,
            serverUrl = prefs[Keys.SERVER_URL] ?: "http://100.64.0.10:8080",
            activeCaregiver = prefs[Keys.ACTIVE_CAREGIVER] ?: "Luis Ramos",
            geminiApiKey = prefs[Keys.GEMINI_API_KEY] ?: "",
            alarmSoundEnabled = prefs[Keys.ALARM_SOUND] ?: true,
            voiceAlertsEnabled = prefs[Keys.VOICE_ALERTS] ?: true,
            lastSyncMillis = prefs[Keys.LAST_SYNC] ?: 0L
        )
    }

    suspend fun setDeviceRole(role: DeviceRole) {
        context.dataStore.edit { it[Keys.DEVICE_ROLE] = role.id }
    }

    suspend fun setServerUrl(url: String) {
        context.dataStore.edit { it[Keys.SERVER_URL] = url.trim() }
    }

    suspend fun setActiveCaregiver(name: String) {
        context.dataStore.edit { it[Keys.ACTIVE_CAREGIVER] = name }
    }

    suspend fun setGeminiApiKey(key: String) {
        context.dataStore.edit { it[Keys.GEMINI_API_KEY] = key.trim() }
    }

    suspend fun setAlarmSoundEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.ALARM_SOUND] = enabled }
    }

    suspend fun setVoiceAlertsEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.VOICE_ALERTS] = enabled }
    }

    suspend fun setLastSyncMillis(millis: Long) {
        context.dataStore.edit { it[Keys.LAST_SYNC] = millis }
    }
}
