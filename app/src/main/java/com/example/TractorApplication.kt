package com.example

import android.app.Application
import android.util.Log
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions

class TractorApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        try {
            if (FirebaseApp.getApps(this).isEmpty()) {
                val options = FirebaseOptions.Builder()
                    .setApplicationId("1:14694293389:android:b1d1514514a580294aa7c4")
                    .setApiKey("AIzaSyCf0pekvdqxRCOnT_Ip0mL48l-rniLgWcc")
                    .setProjectId("tractormate-54881")
                    .setStorageBucket("tractormate-54881.firebasestorage.app")
                    .build()
                FirebaseApp.initializeApp(this, options)
                Log.d("TractorApplication", "FirebaseApp initialized with tractormate-54881 configuration")
            } else {
                Log.d("TractorApplication", "FirebaseApp already initialized by Google Services plugin")
            }
        } catch (e: Exception) {
            Log.e("TractorApplication", "Firebase initialization log", e)
        }
    }
}
