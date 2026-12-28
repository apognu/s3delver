package com.github.apognu.s3delver.data.db

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

enum class TransferDirection { Upload, Download, Copy }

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
  @ColumnInfo(defaultValue = "0") val overwrite: Boolean = false,
  @ColumnInfo(name = "source_bucket_id") val sourceBucketId: Long? = null,
  @ColumnInfo(name = "source_path") val sourcePath: String? = null,
)
