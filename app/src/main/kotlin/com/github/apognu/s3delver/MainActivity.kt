package com.github.apognu.s3delver

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.github.apognu.s3delver.navigation.AppNavigation
import com.github.apognu.s3delver.ui.theme.S3DelverTheme
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
  override fun onCreate(savedInstanceState: Bundle?) {
    enableEdgeToEdge()
    super.onCreate(savedInstanceState)

    setContent {
      S3DelverTheme {
        AppNavigation()
      }
    }
  }
}
