package com.example.utils

import android.content.Context
import android.content.res.Configuration
import android.os.Build
import android.os.LocaleList
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.os.LocaleListCompat
import java.util.Locale

object LocaleHelper {
    const val PREFS_NAME = "tractor_prefs"
    const val KEY_LANGUAGE = "app_language"

    const val LANG_ENGLISH = "en"
    const val LANG_HINDI = "hi"

    fun getSavedLanguageCode(context: Context): String {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getString(KEY_LANGUAGE, LANG_ENGLISH) ?: LANG_ENGLISH
    }

    fun getSavedLanguage(context: Context): AppLanguage {
        val code = getSavedLanguageCode(context)
        return if (code.equals(LANG_HINDI, ignoreCase = true)) AppLanguage.HINDI else AppLanguage.ENGLISH
    }

    fun setLanguage(context: Context, language: AppLanguage) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putString(KEY_LANGUAGE, language.code).apply()
        applyLocale(context, language.code)
    }

    fun applyLocale(context: Context, languageCode: String) {
        val targetLocale = Locale(languageCode)
        Locale.setDefault(targetLocale)

        // Modern runtime locale switching using AppCompatDelegate (works on API 21+ and integrates with Android 13+)
        try {
            val currentLocales = AppCompatDelegate.getApplicationLocales()
            if (currentLocales.toLanguageTags() != languageCode) {
                val appLocale = LocaleListCompat.forLanguageTags(languageCode)
                AppCompatDelegate.setApplicationLocales(appLocale)
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }

        // Also update configuration directly for immediate resource access
        val resources = context.resources
        val configuration = Configuration(resources.configuration)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            val localeList = LocaleList(targetLocale)
            LocaleList.setDefault(localeList)
            configuration.setLocales(localeList)
        } else {
            configuration.setLocale(targetLocale)
        }
        @Suppress("DEPRECATION")
        resources.updateConfiguration(configuration, resources.displayMetrics)
    }

    fun wrapContext(context: Context, languageCode: String): Context {
        val locale = Locale(languageCode)
        Locale.setDefault(locale)

        val config = Configuration(context.resources.configuration)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            val localeList = LocaleList(locale)
            LocaleList.setDefault(localeList)
            config.setLocales(localeList)
        } else {
            config.setLocale(locale)
        }
        return context.createConfigurationContext(config)
    }
}
