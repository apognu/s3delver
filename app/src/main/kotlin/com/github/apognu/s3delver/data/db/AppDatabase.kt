package com.github.apognu.s3delver.data.db

import androidx.room.Database
import androidx.room.RoomDatabase

@Database(entities = [BucketEntity::class], version = 1)
abstract class AppDatabase : RoomDatabase() {
  abstract fun buckets(): BucketDao
}
