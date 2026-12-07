package com.akhil.sarah.data

import android.content.Context
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey

class SecretStore(context: Context) {
    private val prefs = EncryptedSharedPreferences.create(
        context,
        "sarah_secure_settings",
        MasterKey.Builder(context).setKeyScheme(MasterKey.KeyScheme.AES256_GCM).build(),
        EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
        EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
    )
    fun getGeminiKey(): String = prefs.getString("gemini_api_key", "").orEmpty()
    fun setGeminiKey(value: String) { prefs.edit().putString("gemini_api_key", value.trim()).apply() }
    fun getVoiceName(): String = prefs.getString("voice_name", "").orEmpty()
    fun setVoiceName(value: String) { prefs.edit().putString("voice_name", value).apply() }
}
