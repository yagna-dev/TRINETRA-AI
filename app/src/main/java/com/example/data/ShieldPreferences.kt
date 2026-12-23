package com.example.data

import android.content.Context

object ShieldPreferences {
    private const val PREFS_NAME = "trinetra_shield_prefs"
    private const val KEY_AUTO_PROTECT = "auto_protect_shield_enabled"

    fun isShieldActive(context: Context): Boolean {
        return context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getBoolean(KEY_AUTO_PROTECT, true)
    }

    fun setShieldActive(context: Context, enabled: Boolean) {
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_AUTO_PROTECT, enabled)
            .apply()
    }
}
