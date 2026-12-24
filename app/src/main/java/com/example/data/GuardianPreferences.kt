package com.example.data

import android.content.Context

data class GuardianConfig(
    val enabled: Boolean = false,
    val userName: String = "",
    val phoneDigits10: String = ""
) {
    val hasValidPhone: Boolean
        get() = phoneDigits10.length == 10 && phoneDigits10.all { it.isDigit() }

    val fullPhoneNumber: String
        get() = if (hasValidPhone) "+91$phoneDigits10" else ""

    val displayUserName: String
        get() = userName.trim().ifEmpty { "Your family member" }

    val isReadyForAlerts: Boolean
        get() = enabled && hasValidPhone
}

object GuardianPreferences {
    private const val PREFS_NAME = "trinetra_guardian_prefs"
    private const val KEY_ENABLED = "guardian_enabled"
    private const val KEY_USER_NAME = "guardian_user_name"
    private const val KEY_PHONE_DIGITS = "guardian_phone_digits_10"

    fun loadConfig(context: Context): GuardianConfig {
        val prefs = context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val enabled = prefs.getBoolean(KEY_ENABLED, false)
        val name = prefs.getString(KEY_USER_NAME, "").orEmpty()
        val phone = prefs.getString(KEY_PHONE_DIGITS, "").orEmpty()
            .filter { it.isDigit() }
            .take(10)
        return GuardianConfig(
            enabled = enabled,
            userName = name,
            phoneDigits10 = phone
        )
    }

    fun saveConfig(context: Context, config: GuardianConfig) {
        val cleanPhone = config.phoneDigits10.filter { it.isDigit() }.take(10)
        val cleanName = config.userName.trim()
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_ENABLED, config.enabled)
            .putString(KEY_USER_NAME, cleanName)
            .putString(KEY_PHONE_DIGITS, cleanPhone)
            .apply()
    }

    fun setEnabled(context: Context, enabled: Boolean) {
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_ENABLED, enabled)
            .apply()
    }
}
