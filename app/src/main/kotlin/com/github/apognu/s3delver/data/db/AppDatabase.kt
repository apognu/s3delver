package com.github.apognu.s3delver.data.db

import androidx.room.AutoMigration
import androidx.room.Database
import androidx.room.RoomDatabase

@Database(
  entities = [BucketEntity::class, TransferEntity::class],
  version = 2,
  autoMigrations = [AutoMigration(from = 1, to = 2)],
)
abstract class AppDatabase : RoomDatabase() {
  abstract fun buckets(): BucketDao
  abstract fun transfers(): TransferDao
}
