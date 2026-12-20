package com.github.apognu.s3delver.data.s3

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

private const val BUFFER_CAPACITY = 16

// Folders kept on the back stack hold their own listing, so any change to a bucket must reach all of them.
@Singleton
class ListingInvalidations @Inject constructor() {
  private val changes = MutableSharedFlow<Long>(extraBufferCapacity = BUFFER_CAPACITY)

  fun observe(bucketId: Long): Flow<Unit> = changes
    .filter { it == bucketId }
    .map { }

  fun invalidate(bucketId: Long) {
    changes.tryEmit(bucketId)
  }
}
