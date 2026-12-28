package com.github.apognu.s3delver

import android.content.Intent
import android.os.Bundle
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.github.apognu.s3delver.feature.lock.LockableActivity
import com.github.apognu.s3delver.navigation.AppNavigation
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class MainActivity : LockableActivity() {
  private var showTransfers by mutableStateOf(false)

  override fun onCreate(savedInstanceState: Bundle?) {
    enableEdgeToEdge()
    super.onCreate(savedInstanceState)

    if (savedInstanceState == null) {
      handle(intent)
    }

    setLockableContent {
      AppNavigation(
        showTransfers = showTransfers,
        onTransfersShown = { showTransfers = false },
      )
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
