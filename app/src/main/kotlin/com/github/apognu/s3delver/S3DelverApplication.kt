package com.github.apognu.s3delver

import android.app.Application
import androidx.hilt.work.HiltWorkerFactory
import androidx.work.Configuration
import coil3.ImageLoader
import coil3.PlatformContext
import coil3.SingletonImageLoader
import dagger.hilt.android.HiltAndroidApp
import javax.inject.Inject
import javax.inject.Provider

@HiltAndroidApp
class S3DelverApplication : Application(), Configuration.Provider, SingletonImageLoader.Factory {
  @Inject
  lateinit var workerFactory: HiltWorkerFactory

  @Inject
  lateinit var imageLoader: Provider<ImageLoader>

  override val workManagerConfiguration: Configuration
    get() = Configuration.Builder()
      .setWorkerFactory(workerFactory)
      .build()

  override fun newImageLoader(context: PlatformContext): ImageLoader = imageLoader.get()
}
