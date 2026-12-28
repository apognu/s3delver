package com.github.apognu.s3delver

import android.app.Application
import androidx.hilt.work.HiltWorkerFactory
import androidx.work.Configuration
import coil3.ImageLoader
import coil3.PlatformContext
import coil3.SingletonImageLoader
import com.github.apognu.s3delver.feature.lock.AppLock
import dagger.hilt.android.HiltAndroidApp
import javax.inject.Inject
import javax.inject.Provider

@HiltAndroidApp
class S3DelverApplication : Application(), Configuration.Provider, SingletonImageLoader.Factory {
  @Inject
  lateinit var workerFactory: HiltWorkerFactory

  @Inject
  lateinit var imageLoader: Provider<ImageLoader>

  @Inject
  lateinit var appLock: AppLock

  override val workManagerConfiguration: Configuration
    get() = Configuration.Builder()
      .setWorkerFactory(workerFactory)
      .build()

  override fun onCreate() {
    super.onCreate()
    registerActivityLifecycleCallbacks(appLock)
  }

  override fun newImageLoader(context: PlatformContext): ImageLoader = imageLoader.get()
}
