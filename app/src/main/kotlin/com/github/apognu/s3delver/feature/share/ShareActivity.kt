package com.github.apognu.s3delver.feature.share

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.core.content.IntentCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.github.apognu.s3delver.R
import com.github.apognu.s3delver.data.prefs.AppSettings
import com.github.apognu.s3delver.ui.theme.S3DelverTheme
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

@AndroidEntryPoint
class ShareActivity : ComponentActivity() {
  @Inject lateinit var appSettings: AppSettings

  private val viewModel: ShareViewModel by viewModels()

  override fun onCreate(savedInstanceState: Bundle?) {
    enableEdgeToEdge()
    super.onCreate(savedInstanceState)

    val uris = sharedUris(intent)

    if (uris.isEmpty()) {
      finish()
      return
    }

    setContent {
      val settings by appSettings.settings.collectAsStateWithLifecycle()
      val state by viewModel.state.collectAsStateWithLifecycle()

      LaunchedEffect(state.queued) {
        val queued = state.queued ?: return@LaunchedEffect

        if (queued > 0) {
          val destination = state.bucket?.title.orEmpty()
          val text = resources.getQuantityString(R.plurals.share_queued, queued, queued, destination)

          Toast.makeText(this@ShareActivity, text, Toast.LENGTH_SHORT).show()
        }

        finish()
      }

      S3DelverTheme(dynamicColor = settings.dynamicColor, pureBlack = settings.pureBlack) {
        ShareScreen(uris = uris, viewModel = viewModel, onClose = ::finish)
      }
    }
  }

  private fun sharedUris(intent: Intent): List<Uri> = when (intent.action) {
    Intent.ACTION_SEND -> listOfNotNull(IntentCompat.getParcelableExtra(intent, Intent.EXTRA_STREAM, Uri::class.java))
    Intent.ACTION_SEND_MULTIPLE -> IntentCompat.getParcelableArrayListExtra(intent, Intent.EXTRA_STREAM, Uri::class.java).orEmpty()
    else -> emptyList()
  }
}
