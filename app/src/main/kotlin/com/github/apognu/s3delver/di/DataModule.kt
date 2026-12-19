package com.github.apognu.s3delver.di

import android.content.Context
import androidx.room.Room
import androidx.work.WorkManager
import com.github.apognu.s3delver.data.crypto.KeystoreKey
import com.github.apognu.s3delver.data.crypto.SecretCipher
import com.github.apognu.s3delver.data.db.AppDatabase
import com.github.apognu.s3delver.data.db.BucketDao
import com.github.apognu.s3delver.data.db.TransferDao
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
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
}
