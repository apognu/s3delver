package com.github.apognu.s3delver.feature.lock

import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import com.github.apognu.s3delver.R
import com.github.apognu.s3delver.data.prefs.AppSettings
import com.github.apognu.s3delver.feature.browser.Placeholder
import com.github.apognu.s3delver.ui.theme.S3DelverTheme
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import javax.inject.Inject

@AndroidEntryPoint
class LockActivity : ComponentActivity() {
  @Inject lateinit var appSettings: AppSettings
  @Inject lateinit var appLock: AppLock

  private var error by mutableStateOf<String?>(null)
  private var prompt: Job? = null
  private var prompted = false

  override fun onCreate(savedInstanceState: Bundle?) {
    enableEdgeToEdge()
    super.onCreate(savedInstanceState)

    setContent {
      val settings by appSettings.settings.collectAsStateWithLifecycle()

      BackHandler { leave() }

      S3DelverTheme(dynamicColor = settings.dynamicColor, pureBlack = settings.pureBlack) {
        Surface(Modifier.fillMaxSize()) {
          Placeholder(
            icon = Icons.Rounded.Lock,
            title = stringResource(R.string.lock_title),
            body = error ?: stringResource(R.string.lock_body),
            containerColor = MaterialTheme.colorScheme.primaryContainer,
            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
            bottomPadding = 0.dp,
          ) {
            Button(onClick = ::unlock) {
              Text(stringResource(R.string.lock_unlock))
            }
          }
        }
      }
    }
  }

  override fun onStart() {
    super.onStart()
    prompted = false
  }

  override fun onResume() {
    super.onResume()

    when {
      // Another task of the application may have been unlocked in the meantime.
      !appLock.locked.value -> close()

      !prompted -> unlock()
    }
  }

  override fun onStop() {
    super.onStop()
    prompt?.cancel()
  }

  private fun unlock() {
    if (prompt?.isActive == true) {
      return
    }

    prompted = true
    error = null

    prompt = lifecycleScope.launch {
      when (val result = authenticate(getString(R.string.lock_prompt))) {
        Authentication.Success -> {
          appLock.unlock()
          close()
        }

        Authentication.Cancelled -> Unit

        is Authentication.Failed -> error = result.message
      }
    }
  }

  private fun close() {
    setResult(RESULT_OK)
    finish()
  }

  private fun leave() {
    if (intent.getBooleanExtra(EXTRA_CLOSES_CALLER, false)) {
      finish()
    } else {
      moveTaskToBack(true)
    }
  }

  companion object {
    private const val EXTRA_CLOSES_CALLER = "closes_caller"

    fun intent(context: Context, closesCaller: Boolean): Intent = Intent(context, LockActivity::class.java)
      .putExtra(EXTRA_CLOSES_CALLER, closesCaller)
      .addFlags(Intent.FLAG_ACTIVITY_NO_ANIMATION)
  }
}
