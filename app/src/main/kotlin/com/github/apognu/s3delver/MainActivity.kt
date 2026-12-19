package com.github.apognu.s3delver

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.github.apognu.s3delver.data.prefs.AppSettings
import com.github.apognu.s3delver.navigation.AppNavigation
import com.github.apognu.s3delver.ui.theme.S3DelverTheme
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
  @Inject lateinit var appSettings: AppSettings

  private var showTransfers by mutableStateOf(false)

  override fun onCreate(savedInstanceState: Bundle?) {
    enableEdgeToEdge()
    super.onCreate(savedInstanceState)

    if (savedInstanceState == null) {
      handle(intent)
    }

    setContent {
      val settings by appSettings.settings.collectAsStateWithLifecycle()

      S3DelverTheme(dynamicColor = settings.dynamicColor, pureBlack = settings.pureBlack) {
        AppNavigation(
          showTransfers = showTransfers,
          onTransfersShown = { showTransfers = false },
        )
      }
    }
  }

  override fun onNewIntent(intent: Intent) {
    super.onNewIntent(intent)
    handle(intent)
  }

  private fun handle(intent: Intent) {
    if (intent.action == ACTION_SHOW_TRANSFERS) {
      showTransfers = true
    }
  }

  companion object {
    const val ACTION_SHOW_TRANSFERS = "com.github.apognu.s3delver.SHOW_TRANSFERS"
  }
}
