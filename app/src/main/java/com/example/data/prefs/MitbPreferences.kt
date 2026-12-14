package com.example.data.prefs

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.security.MessageDigest
import java.security.SecureRandom

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "mitb_secure_prefs")

class MitbPreferences(private val context: Context) {

    private object Keys {
        val PIN_HASH = stringPreferencesKey("vault_pin_hash")
        val PIN_SALT = stringPreferencesKey("vault_pin_salt")
        val SHARE_LOCKED = booleanPreferencesKey("share_export_locked")
        val DARK_THEME = booleanPreferencesKey("dark_theme")
        val AUTO_SPEAK_VOICE_CHAT = booleanPreferencesKey("auto_speak_voice_chat")
        val SELECTED_LANG = stringPreferencesKey("selected_voice_lang")
        val INSTALLED_LANGUAGES = stringSetPreferencesKey("installed_languages")
    }

    val hasPinConfigured: Flow<Boolean> = context.dataStore.data.map { prefs ->
        !prefs[Keys.PIN_HASH].isNullOrEmpty()
    }

    val isShareLocked: Flow<Boolean> = context.dataStore.data.map { prefs ->
        prefs[Keys.SHARE_LOCKED] ?: true
    }

    val isDarkTheme: Flow<Boolean> = context.dataStore.data.map { prefs ->
        prefs[Keys.DARK_THEME] ?: false
    }

    val autoSpeakVoiceChat: Flow<Boolean> = context.dataStore.data.map { prefs ->
        prefs[Keys.AUTO_SPEAK_VOICE_CHAT] ?: true
    }

    val selectedVoiceLanguage: Flow<String> = context.dataStore.data.map { prefs ->
        prefs[Keys.SELECTED_LANG] ?: "ar"
    }

    val installedLanguages: Flow<Set<String>> = context.dataStore.data.map { prefs ->
        prefs[Keys.INSTALLED_LANGUAGES] ?: setOf("ar", "en")
    }

    suspend fun setPrivacyPin(pin: String) {
        val saltBytes = ByteArray(16).apply { SecureRandom().nextBytes(this) }
        val salt = saltBytes.joinToString("") { "%02x".format(it) }
        val hash = sha256(salt + pin)
        context.dataStore.edit { prefs ->
            prefs[Keys.PIN_SALT] = salt
            prefs[Keys.PIN_HASH] = hash
        }
    }

    suspend fun verifyPrivacyPin(pin: String): Boolean {
        val prefs = context.dataStore.data.first()
        val storedHash = prefs[Keys.PIN_HASH] ?: return false
        val salt = prefs[Keys.PIN_SALT] ?: return false
        return sha256(salt + pin) == storedHash
    }

    suspend fun setShareLocked(locked: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[Keys.SHARE_LOCKED] = locked
        }
    }

    suspend fun setDarkTheme(dark: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[Keys.DARK_THEME] = dark
        }
    }

    suspend fun setAutoSpeakVoiceChat(enabled: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[Keys.AUTO_SPEAK_VOICE_CHAT] = enabled
        }
    }

    suspend fun setVoiceLanguage(langCode: String) {
        context.dataStore.edit { prefs ->
            prefs[Keys.SELECTED_LANG] = langCode
        }
    }

    suspend fun markLanguageInstalled(langCode: String) {
        context.dataStore.edit { prefs ->
            val current = prefs[Keys.INSTALLED_LANGUAGES] ?: setOf("ar", "en")
            prefs[Keys.INSTALLED_LANGUAGES] = current + langCode
        }
    }

    private fun sha256(input: String): String {
        val bytes = MessageDigest.getInstance("SHA-256").digest(input.toByteArray(Charsets.UTF_8))
        return bytes.joinToString("") { "%02x".format(it) }
    }
}
