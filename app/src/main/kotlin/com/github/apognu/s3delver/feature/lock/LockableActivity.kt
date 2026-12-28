package com.github.apognu.s3delver.feature.lock

import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts.StartActivityForResult
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import com.github.apognu.s3delver.data.prefs.AppSettings
import com.github.apognu.s3delver.ui.theme.S3DelverTheme
import kotlinx.coroutines.launch
import javax.inject.Inject

// The lock is an activity of its own because dialogs and sheets are drawn in separate windows, above anything this one could show.
abstract class LockableActivity : ComponentActivity() {
  @Inject lateinit var appSettings: AppSettings
  @Inject lateinit var appLock: AppLock

  // Whether refusing to unlock closes this activity, instead of leaving the application.
  protected open val closedByLock = false

  private val unlock = registerForActivityResult(StartActivityForResult()) { result ->
    if (closedByLock && result.resultCode != RESULT_OK) {
      finish()
    }
  }

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)

    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
      lifecycleScope.launch {
        appSettings.settings.collect { setRecentsScreenshotEnabled(!it.appLock) }
      }
    }
  }

  // The answer of the lock is delivered between start and resume, and may have finished this activity.
  override fun onResume() {
    super.onResume()

    if (appLock.locked.value && !isFinishing) {
      unlock.launch(LockActivity.intent(this, closedByLock))
    }
  }

  protected fun setLockableContent(content: @Composable () -> Unit) = setContent {
    val settings by appSettings.settings.collectAsStateWithLifecycle()
    val locked by appLock.locked.collectAsStateWithLifecycle()

    // Kept once shown, since locking again must not lose the state of the screens.
    var revealed by remember { mutableStateOf(!appLock.locked.value) }

    LaunchedEffect(locked) {
      if (!locked) {
        revealed = true
      }
    }

    S3DelverTheme(dynamicColor = settings.dynamicColor, pureBlack = settings.pureBlack) {
      if (revealed) {
        content()
      }
    }
  }
}
