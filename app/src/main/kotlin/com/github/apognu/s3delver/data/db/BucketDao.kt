package com.github.apognu.s3delver.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface BucketDao {
  @Query("SELECT * FROM buckets ORDER BY created_at")
  fun observeAll(): Flow<List<BucketEntity>>

  @Query("SELECT * FROM buckets WHERE id = :id")
  suspend fun get(id: Long): BucketEntity?

  @Query("SELECT * FROM buckets WHERE config_id = :configId ORDER BY created_at")
  suspend fun config(configId: Long): List<BucketEntity>

  @Insert
  suspend fun insert(bucket: BucketEntity): Long

  @Update
  suspend fun update(buckets: List<BucketEntity>)

  @Query("UPDATE buckets SET config_id = :configId WHERE id IN (:ids)")
  suspend fun assignConfig(ids: List<Long>, configId: Long)

  @Query("DELETE FROM buckets WHERE id IN (:ids)")
  suspend fun delete(ids: List<Long>)
}
