package com.viptube.app.core.util

import android.content.Context
import android.content.SharedPreferences

class AppPreferences(context: Context) {
    private val prefs: SharedPreferences =
        context.getSharedPreferences("viptube_prefs", Context.MODE_PRIVATE)

    var autoSkipSponsor: Boolean
        get() = prefs.getBoolean("auto_skip_sponsor", true)
        set(value) = prefs.edit().putBoolean("auto_skip_sponsor", value).apply()

    var pipEnabled: Boolean
        get() = prefs.getBoolean("pip_enabled", true)
        set(value) = prefs.edit().putBoolean("pip_enabled", value).apply()

    var autoClearCache: Boolean
        get() = prefs.getBoolean("auto_clear_cache", true)
        set(value) = prefs.edit().putBoolean("auto_clear_cache", value).apply()

    var autoClearThresholdMb: Int
        get() = prefs.getInt("auto_clear_threshold_mb", 150)
        set(value) = prefs.edit().putInt("auto_clear_threshold_mb", value).apply()

    var preferredQuality: Int
        get() = prefs.getInt("preferred_quality", 720)
        set(value) = prefs.edit().putInt("preferred_quality", value).apply()

    var geminiApiKey: String
        get() = prefs.getString("gemini_api_key", "") ?: ""
        set(value) = prefs.edit().putString("gemini_api_key", value.trim()).apply()
}
