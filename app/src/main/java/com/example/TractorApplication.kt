package com.example

import android.app.Application
import android.content.Context
import android.util.Log
import com.example.utils.LocaleHelper
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions

class TractorApplication : Application() {
    override fun attachBaseContext(base: Context) {
        val savedLang = LocaleHelper.getSavedLanguageCode(base)
        super.attachBaseContext(LocaleHelper.wrapContext(base, savedLang))
    }

    override fun onCreate() {
        super.onCreate()
        try {
            val savedLang = LocaleHelper.getSavedLanguageCode(this)
            LocaleHelper.applyLocale(this, savedLang)
        } catch (e: Exception) {
            Log.e("TractorApplication", "Failed to apply saved locale on launch", e)
        }
        try {
            if (FirebaseApp.getApps(this).isEmpty()) {
                val options = FirebaseOptions.Builder()
                    .setApplicationId("1:934962375619:android:20ff1ec39c23a63b78ab76")
                    .setApiKey("AIzaSyCxodaqCoLY_W3JZgH5zR61a9no-38rPxs")
                    .setProjectId("tractormate65")
                    .setStorageBucket("tractormate65.firebasestorage.app")
                    .build()
                FirebaseApp.initializeApp(this, options)
                Log.d("TractorApplication", "FirebaseApp initialized with tractormate65 configuration")
            } else {
                Log.d("TractorApplication", "FirebaseApp already initialized by Google Services plugin")
            }
        } catch (e: Exception) {
            Log.e("TractorApplication", "Firebase initialization log", e)
        }
    }
}
