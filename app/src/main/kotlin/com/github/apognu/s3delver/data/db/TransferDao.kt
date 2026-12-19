package com.github.apognu.s3delver.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface TransferDao {
  @Query("SELECT * FROM transfers ORDER BY created_at DESC")
  fun observeAll(): Flow<List<TransferEntity>>

  @Query("SELECT * FROM transfers")
  suspend fun all(): List<TransferEntity>

  @Query("SELECT * FROM transfers WHERE id = :id")
  suspend fun get(id: String): TransferEntity?

  @Insert
  suspend fun insert(transfer: TransferEntity)

  @Query("DELETE FROM transfers WHERE id IN (:ids)")
  suspend fun delete(ids: List<String>)
}
