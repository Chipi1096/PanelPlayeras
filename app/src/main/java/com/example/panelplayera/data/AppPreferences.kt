package com.example.panelplayera.data

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit

class AppPreferences(context: Context) {
    private val prefs: SharedPreferences = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    
    var bucketName: String
        get() = prefs.getString(KEY_BUCKET_NAME, "") ?: ""
        set(value) = prefs.edit { putString(KEY_BUCKET_NAME, value) }
        
    var bucketId: String
        get() = prefs.getString(KEY_BUCKET_ID, "") ?: ""
        set(value) = prefs.edit { putString(KEY_BUCKET_ID, value) }
        
    var endpoint: String
        get() = prefs.getString(KEY_ENDPOINT, "f004.backblazeb2.com") ?: "f004.backblazeb2.com"
        set(value) = prefs.edit { putString(KEY_ENDPOINT, value) }
        
    var applicationKeyId: String
        get() = prefs.getString(KEY_APPLICATION_KEY_ID, "") ?: ""
        set(value) = prefs.edit { putString(KEY_APPLICATION_KEY_ID, value) }
        
    var applicationKey: String
        get() = prefs.getString(KEY_APPLICATION_KEY, "") ?: ""
        set(value) = prefs.edit { putString(KEY_APPLICATION_KEY, value) }
        
    var refreshInterval: Long
        get() = prefs.getLong(KEY_REFRESH_INTERVAL, 30000)
        set(value) = prefs.edit { putLong(KEY_REFRESH_INTERVAL, value) }
        
    var displayDuration: Long
        get() = prefs.getLong(KEY_DISPLAY_DURATION, 10000)
        set(value) = prefs.edit { putLong(KEY_DISPLAY_DURATION, value) }
        
    var updateMode: String
        get() = prefs.getString(KEY_UPDATE_MODE, "MANUAL") ?: "MANUAL"
        set(value) = prefs.edit { putString(KEY_UPDATE_MODE, value) }
        
    var autoUpdateInterval: Long
        get() = prefs.getLong(KEY_AUTO_UPDATE_INTERVAL, 30000L)
        set(value) = prefs.edit { putLong(KEY_AUTO_UPDATE_INTERVAL, value) }
        
    fun isConfigured(): Boolean = bucketName.isNotEmpty() && bucketId.isNotEmpty()
    
    companion object {
        private const val PREFS_NAME = "panel_playera_prefs"
        private const val KEY_BUCKET_NAME = "bucket_name"
        private const val KEY_BUCKET_ID = "bucket_id"
        private const val KEY_ENDPOINT = "endpoint"
        private const val KEY_APPLICATION_KEY_ID = "application_key_id"
        private const val KEY_APPLICATION_KEY = "application_key"
        private const val KEY_REFRESH_INTERVAL = "refresh_interval"
        private const val KEY_DISPLAY_DURATION = "display_duration"
        private const val KEY_UPDATE_MODE = "update_mode"
        private const val KEY_AUTO_UPDATE_INTERVAL = "auto_update_interval"
    }
} 