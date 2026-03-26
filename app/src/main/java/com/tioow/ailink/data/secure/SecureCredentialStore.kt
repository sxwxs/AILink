package com.tioow.ailink.data.secure

import android.content.Context
import android.content.SharedPreferences
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey

class SecureCredentialStore(context: Context) {
    private val masterKey = MasterKey.Builder(context)
        .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
        .build()

    private val prefs: SharedPreferences = EncryptedSharedPreferences.create(
        context,
        "ailink_secure_prefs",
        masterKey,
        EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
        EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
    )

    fun savePassword(endpointId: Long, password: String) {
        prefs.edit().putString("pwd_$endpointId", password).apply()
    }

    fun getPassword(endpointId: Long): String? {
        return prefs.getString("pwd_$endpointId", null)
    }

    fun deletePassword(endpointId: Long) {
        prefs.edit().remove("pwd_$endpointId").apply()
    }

    fun saveTimeout(timeoutSeconds: Int) {
        prefs.edit().putInt("api_timeout", timeoutSeconds).apply()
    }

    fun getTimeout(): Int {
        return prefs.getInt("api_timeout", 60)
    }
}
