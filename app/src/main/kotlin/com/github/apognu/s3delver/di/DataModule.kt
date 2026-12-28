package com.github.apognu.s3delver.di

import android.content.Context
import androidx.room.Room
import androidx.work.WorkManager
import coil3.ImageLoader
import coil3.disk.DiskCache
import coil3.gif.AnimatedImageDecoder
import com.github.apognu.s3delver.data.crypto.KeystoreKey
import com.github.apognu.s3delver.data.crypto.SecretCipher
import com.github.apognu.s3delver.data.db.AppDatabase
import com.github.apognu.s3delver.data.db.BucketDao
import com.github.apognu.s3delver.data.db.TransferDao
import com.github.apognu.s3delver.data.images.ObjectImageFetcher
import com.github.apognu.s3delver.data.images.ObjectImageKeyer
import com.github.apognu.s3delver.data.images.ObjectThumbnailFetcher
import com.github.apognu.s3delver.data.images.ObjectThumbnailKeyer
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import okio.Path.Companion.toOkioPath
import java.io.File
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DataModule {
  @Provides
  @Singleton
  fun database(@ApplicationContext context: Context): AppDatabase =
    Room.databaseBuilder(context, AppDatabase::class.java, "s3delver.db").build()

  @Provides
  fun bucketDao(database: AppDatabase): BucketDao = database.buckets()

  @Provides
  fun transferDao(database: AppDatabase): TransferDao = database.transfers()

  @Provides
  @Singleton
  fun secretCipher(): SecretCipher = SecretCipher(KeystoreKey::getOrCreate)

  @Provides
  @Singleton
  fun workManager(@ApplicationContext context: Context): WorkManager = WorkManager.getInstance(context)

  @Provides
  @Singleton
  fun imageLoader(
    @ApplicationContext context: Context,
    keyer: ObjectImageKeyer,
    fetcher: ObjectImageFetcher.Factory,
    thumbnailKeyer: ObjectThumbnailKeyer,
    thumbnailFetcher: ObjectThumbnailFetcher.Factory,
  ): ImageLoader =
    ImageLoader.Builder(context)
      .components {
        add(keyer)
        add(fetcher)
        add(thumbnailKeyer)
        add(thumbnailFetcher)
        add(AnimatedImageDecoder.Factory())
      }
      .diskCache { DiskCache.Builder().directory(File(context.cacheDir, "images").toOkioPath()).build() }
      .build()
}
