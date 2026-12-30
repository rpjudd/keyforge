package com.keyforge.app.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.keyforge.app.domain.BuiltInPresets
import com.keyforge.app.domain.PasswordRuleConfig
import com.keyforge.app.domain.RuleProfile
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "keyforge_rules")

/**
 * Persists user-created rule profiles, last active rule configuration, and UI settings.
 * Never persists generated passwords or password history to disk.
 */
class ProfileRepository(private val context: Context) {
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    val savedProfiles: Flow<List<RuleProfile>> = context.dataStore.data.map { prefs ->
        val raw = prefs[KEY_SAVED_PROFILES] ?: return@map emptyList()
        runCatching { json.decodeFromString<List<RuleProfile>>(raw) }.getOrDefault(emptyList())
    }

    val lastConfig: Flow<PasswordRuleConfig> = context.dataStore.data.map { prefs ->
        val raw = prefs[KEY_LAST_CONFIG] ?: return@map BuiltInPresets.STRONG.config
        runCatching { json.decodeFromString<PasswordRuleConfig>(raw) }
            .getOrDefault(BuiltInPresets.STRONG.config)
    }

    val settings: Flow<AppSettings> = context.dataStore.data.map { prefs ->
        val raw = prefs[KEY_SETTINGS] ?: return@map AppSettings()
        runCatching { json.decodeFromString<AppSettings>(raw) }.getOrDefault(AppSettings())
    }

    suspend fun saveProfiles(profiles: List<RuleProfile>) {
        context.dataStore.edit { prefs ->
            prefs[KEY_SAVED_PROFILES] = json.encodeToString(profiles)
        }
    }

    suspend fun saveLastConfig(config: PasswordRuleConfig) {
        context.dataStore.edit { prefs ->
            prefs[KEY_LAST_CONFIG] = json.encodeToString(config)
        }
    }

    suspend fun saveSettings(settings: AppSettings) {
        context.dataStore.edit { prefs ->
            prefs[KEY_SETTINGS] = json.encodeToString(settings)
        }
    }

    private companion object {
        val KEY_SAVED_PROFILES = stringPreferencesKey("saved_rule_profiles")
        val KEY_LAST_CONFIG = stringPreferencesKey("last_rule_config")
        val KEY_SETTINGS = stringPreferencesKey("app_settings")
    }
}
