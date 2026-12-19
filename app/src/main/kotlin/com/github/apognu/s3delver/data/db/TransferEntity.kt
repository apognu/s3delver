package com.github.apognu.s3delver.data.db

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

enum class TransferDirection { Upload, Download }

@Entity(
  tableName = "transfers",
  foreignKeys = [
    ForeignKey(
      entity = BucketEntity::class,
      parentColumns = ["id"],
      childColumns = ["bucket_id"],
      onDelete = ForeignKey.CASCADE,
    ),
  ],
  indices = [Index("bucket_id")],
)
data class TransferEntity(
  @PrimaryKey val id: String,
  val direction: TransferDirection,
  @ColumnInfo(name = "bucket_id") val bucketId: Long,
  val path: String,
  val uri: String,
  val size: Long?,
  @ColumnInfo(name = "content_type") val contentType: String?,
  @ColumnInfo(name = "created_at") val createdAt: Long,
)
