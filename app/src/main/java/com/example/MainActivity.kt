package com.example

import android.content.Context
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import com.example.services.firebase.configureAppCheck
import com.example.ui.screens.AppNavigation
import com.example.ui.theme.MyApplicationTheme
import com.example.ui.viewmodel.AppViewModel
import com.example.utils.LocaleHelper

class MainActivity : AppCompatActivity() {
  private val viewModel: AppViewModel by viewModels()

  override fun attachBaseContext(newBase: Context) {
    val savedLang = LocaleHelper.getSavedLanguageCode(newBase)
    super.attachBaseContext(LocaleHelper.wrapContext(newBase, savedLang))
  }

  override fun onCreate(savedInstanceState: Bundle?) {
    val savedLang = LocaleHelper.getSavedLanguageCode(this)
    LocaleHelper.applyLocale(this, savedLang)
    super.onCreate(savedInstanceState)
    configureAppCheck(this, intent)
    enableEdgeToEdge()
    setContent {
      MyApplicationTheme {
        AppNavigation(viewModel)
      }
    }
  }

  override fun onConfigurationChanged(newConfig: android.content.res.Configuration) {
    super.onConfigurationChanged(newConfig)
    val savedLang = LocaleHelper.getSavedLanguageCode(this)
    LocaleHelper.applyLocale(this, savedLang)
  }

  override fun onStop() {
    super.onStop()
    try {
      viewModel.triggerAutoBackup()
    } catch (e: Exception) {
      e.printStackTrace()
    }
  }
}

