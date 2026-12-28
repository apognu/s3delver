package com.github.apognu.s3delver.data.db

import androidx.room.AutoMigration
import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.migration.AutoMigrationSpec
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
  entities = [BucketEntity::class, TransferEntity::class],
  version = 4,
  autoMigrations = [
    AutoMigration(from = 1, to = 2),
    AutoMigration(from = 2, to = 3, spec = AppDatabase.OwnConfigurations::class),
    AutoMigration(from = 3, to = 4),
  ],
)
abstract class AppDatabase : RoomDatabase() {
  abstract fun buckets(): BucketDao
  abstract fun transfers(): TransferDao

  class OwnConfigurations : AutoMigrationSpec {
    override fun onPostMigrate(db: SupportSQLiteDatabase) {
      db.execSQL("UPDATE buckets SET config_id = id")
    }
  }
}
