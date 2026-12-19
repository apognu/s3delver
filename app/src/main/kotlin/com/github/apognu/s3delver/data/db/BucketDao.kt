package com.github.apognu.s3delver.data.db

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface BucketDao {
  @Query("SELECT * FROM buckets ORDER BY created_at")
  fun observeAll(): Flow<List<BucketEntity>>

  @Query("SELECT * FROM buckets WHERE id = :id")
  suspend fun get(id: Long): BucketEntity?

  @Upsert
  suspend fun upsert(bucket: BucketEntity): Long

  @Query("DELETE FROM buckets WHERE id = :id")
  suspend fun delete(id: Long)
}
