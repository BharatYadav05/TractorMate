package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.ui.screens.AppNavigation
import com.example.ui.theme.MyApplicationTheme
import com.example.ui.viewmodel.AppViewModel

class MainActivity : androidx.fragment.app.FragmentActivity() {
  private lateinit var viewModel: AppViewModel

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableEdgeToEdge()
    setContent {
      MyApplicationTheme {
        viewModel = viewModel()
        AppNavigation(viewModel)
      }
    }
  }

  override fun onStop() {
    super.onStop()
    if (::viewModel.isInitialized) {
      viewModel.triggerAutoBackup()
    }
  }
}
