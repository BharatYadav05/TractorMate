package com.example.services.backup

import android.content.Context
import com.example.data.AppDatabase
import androidx.sqlite.db.SimpleSQLiteQuery

object BackupService {

    fun savePreferencesToDatabase(context: Context, database: AppDatabase) {
        try {
            val sdb = database.openHelper.writableDatabase
            sdb.execSQL("CREATE TABLE IF NOT EXISTS app_preferences (pref_key TEXT PRIMARY KEY, pref_val TEXT)")
            sdb.execSQL("DELETE FROM app_preferences WHERE pref_key = 'security_pin'")
            sdb.execSQL("DELETE FROM app_preferences WHERE pref_key = 'local_backup_folder_uri'")
            val prefs = context.getSharedPreferences("tractor_prefs", Context.MODE_PRIVATE)
            val preferencesToSave = mapOf(
                "user_name" to (prefs.getString("user_name", "") ?: ""),
                "tractor_name" to (prefs.getString("tractor_name", "") ?: ""),
                "default_rate_cultivator" to prefs.getFloat("default_rate_cultivator", 0f).toString(),
                "default_rate_rotavator" to prefs.getFloat("default_rate_rotavator", 0f).toString(),
                "onboarding_completed" to "true",
                "registration_time" to prefs.getLong("registration_time", 0L).toString(),
                "local_auto_backup_enabled" to prefs.getBoolean("local_auto_backup_enabled", true).toString(),
                "wifi_only_enabled" to prefs.getBoolean("wifi_only_enabled", false).toString()
            )
            preferencesToSave.forEach { (key, valStr) ->
                sdb.execSQL("INSERT OR REPLACE INTO app_preferences (pref_key, pref_val) VALUES (?, ?)", arrayOf(key, valStr))
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    fun restorePreferencesFromDatabase(context: Context, database: AppDatabase) {
        try {
            val sdb = database.openHelper.writableDatabase
            sdb.query(SimpleSQLiteQuery("SELECT pref_key, pref_val FROM app_preferences")).use { cursor ->
                val keyIndex = cursor.getColumnIndex("pref_key")
                val valIndex = cursor.getColumnIndex("pref_val")
                if (keyIndex != -1 && valIndex != -1) {
                    val prefs = context.getSharedPreferences("tractor_prefs", Context.MODE_PRIVATE)
                    val editor = prefs.edit()
                    while (cursor.moveToNext()) {
                        val key = cursor.getString(keyIndex)
                        val value = cursor.getString(valIndex)
                        if (key != null && value != null) {
                            when (key) {
                                "user_name" -> editor.putString("user_name", value)
                                "tractor_name" -> editor.putString("tractor_name", value)
                                "onboarding_completed" -> editor.putBoolean("onboarding_completed", value.toBoolean())
                                "default_rate_cultivator" -> {
                                    val f = value.toFloatOrNull()
                                    if (f != null) editor.putFloat("default_rate_cultivator", f)
                                }
                                "default_rate_rotavator" -> {
                                    val f = value.toFloatOrNull()
                                    if (f != null) editor.putFloat("default_rate_rotavator", f)
                                }
                                "registration_time" -> {
                                    val l = value.toLongOrNull()
                                    if (l != null) editor.putLong("registration_time", l)
                                }
                                "local_auto_backup_enabled" -> editor.putBoolean("local_auto_backup_enabled", value.toBoolean())
                                "wifi_only_enabled" -> editor.putBoolean("wifi_only_enabled", value.toBoolean())
                            }
                        }
                    }
                    editor.apply()
                }
            }
        } catch (e: Exception) {
            e.printStackTrace()
            // Ignore - table might not exist in older backups
        }
    }
}
