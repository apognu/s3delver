package com.github.apognu.s3delver.data.buckets

import androidx.room.withTransaction
import com.github.apognu.s3delver.data.crypto.SecretCipher
import com.github.apognu.s3delver.data.db.AppDatabase
import com.github.apognu.s3delver.data.db.BucketDao
import com.github.apognu.s3delver.data.db.BucketEntity
import com.github.apognu.s3delver.data.s3.S3Connection
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.withContext

@Singleton
class BucketRepository @Inject constructor(
  private val database: AppDatabase,
  private val dao: BucketDao,
  private val cipher: SecretCipher,
) {
  private val cache = ConcurrentHashMap<Long, Bucket>()

  fun observeAll(): Flow<List<Bucket>> =
    dao.observeAll()
      .map { it.toBuckets() }
      .onEach { buckets -> buckets.forEach { cache[it.id] = it } }
      .flowOn(Dispatchers.Default)

  // Lets screens render bucket details on their first frame instead of popping them in after a query.
  fun peek(id: Long): Bucket? = cache[id]

  suspend fun get(id: Long): Bucket? = configOf(id).find { it.id == id }?.also { cache[id] = it }

  suspend fun configOf(id: Long): List<Bucket> = withContext(Dispatchers.Default) {
    dao.get(id)?.let { dao.config(it.configId).toBuckets() }.orEmpty()
  }

  // Buckets keep their row when their name stays in the configuration, so their transfers survive the edit.
  suspend fun saveConfig(configId: Long, buckets: List<Bucket>) = withContext(Dispatchers.Default) {
    database.withTransaction {
      val existing = if (configId == 0L) emptyMap() else dao.config(configId).associateBy { it.bucket }
      val names = buckets.map { it.name }.toSet()
      val now = System.currentTimeMillis()

      val entities = buckets.mapIndexed { index, bucket ->
        val current = existing[bucket.name]

        bucket.toEntity(id = current?.id ?: 0, configId = configId, createdAt = current?.createdAt ?: (now + index))
      }

      dao.delete(existing.values.filter { it.bucket !in names }.map { it.id })
      dao.update(entities.filter { it.id != 0L })

      val inserted = entities.filter { it.id == 0L }.map { dao.insert(it) }

      if (configId == 0L && inserted.isNotEmpty()) {
        dao.assignConfig(inserted, inserted.first())
      }
    }

    cache.clear()
  }

  suspend fun delete(id: Long) {
    dao.delete(listOf(id))
    cache.clear()
  }

  private fun List<BucketEntity>.toBuckets(): List<Bucket> {
    val sizes = groupingBy { it.configId }.eachCount()

    return map { it.toBucket(shared = sizes.getValue(it.configId) > 1) }
  }

  private fun BucketEntity.toBucket(shared: Boolean) = Bucket(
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
    configId = configId,
    shared = shared,
    readOnly = readOnly,
  )

  private fun Bucket.toEntity(id: Long, configId: Long, createdAt: Long) = BucketEntity(
    id = id,
    configId = configId,
    displayName = displayName,
    endpoint = connection.endpoint,
    region = connection.region,
    bucket = name,
    accessKey = connection.accessKey,
    encryptedSecretKey = cipher.encrypt(connection.secretKey),
    pathStyle = connection.pathStyle,
    rootPrefix = rootPrefix,
    createdAt = createdAt,
    readOnly = readOnly,
  )
}
