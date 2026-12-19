package com.github.apognu.s3delver.data.buckets

import com.github.apognu.s3delver.data.crypto.SecretCipher
import com.github.apognu.s3delver.data.db.BucketDao
import com.github.apognu.s3delver.data.db.BucketEntity
import com.github.apognu.s3delver.data.s3.S3Connection
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

@Singleton
class BucketRepository @Inject constructor(
  private val dao: BucketDao,
  private val cipher: SecretCipher,
) {
  fun observeAll(): Flow<List<Bucket>> =
    dao.observeAll()
      .map { entities -> entities.map { it.toBucket() } }
      .flowOn(Dispatchers.Default)

  suspend fun get(id: Long): Bucket? = withContext(Dispatchers.Default) {
    dao.get(id)?.toBucket()
  }

  suspend fun save(bucket: Bucket): Long = withContext(Dispatchers.Default) {
    val createdAt = dao.get(bucket.id)?.createdAt ?: System.currentTimeMillis()
    val id = dao.upsert(bucket.toEntity(createdAt))

    if (id == -1L) bucket.id else id
  }

  suspend fun delete(id: Long) {
    dao.delete(id)
  }

  private fun BucketEntity.toBucket() = Bucket(
    id = id,
    displayName = displayName,
    connection = S3Connection(
      endpoint = endpoint,
      region = region,
      accessKey = accessKey,
      secretKey = cipher.decrypt(encryptedSecretKey),
      pathStyle = pathStyle,
    ),
    name = bucket,
    rootPrefix = rootPrefix,
  )

  private fun Bucket.toEntity(createdAt: Long) = BucketEntity(
    id = id,
    displayName = displayName,
    endpoint = connection.endpoint,
    region = connection.region,
    bucket = name,
    accessKey = connection.accessKey,
    encryptedSecretKey = cipher.encrypt(connection.secretKey),
    pathStyle = connection.pathStyle,
    rootPrefix = rootPrefix,
    createdAt = createdAt,
  )
}
