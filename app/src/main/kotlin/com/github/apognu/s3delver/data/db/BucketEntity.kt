package com.github.apognu.s3delver.data.db

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "buckets", indices = [Index("config_id")])
data class BucketEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0,
  @ColumnInfo(name = "config_id", defaultValue = "0") val configId: Long = 0,
  @ColumnInfo(name = "display_name") val displayName: String,
  val endpoint: String,
  val region: String,
  val bucket: String,
  @ColumnInfo(name = "access_key") val accessKey: String,
  @ColumnInfo(name = "encrypted_secret_key") val encryptedSecretKey: String,
  @ColumnInfo(name = "path_style") val pathStyle: Boolean,
  @ColumnInfo(name = "root_prefix") val rootPrefix: String,
  @ColumnInfo(name = "created_at") val createdAt: Long,
  @ColumnInfo(name = "read_only", defaultValue = "0") val readOnly: Boolean = false,
)
