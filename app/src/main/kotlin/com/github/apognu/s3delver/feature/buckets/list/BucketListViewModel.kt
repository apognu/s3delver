package com.github.apognu.s3delver.feature.buckets.list

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.github.apognu.s3delver.data.buckets.Bucket
import com.github.apognu.s3delver.data.buckets.BucketRepository
import com.github.apognu.s3delver.data.s3.Endpoint
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class BucketGroup(
  val key: String,
  val title: String?,
  val buckets: List<Bucket>,
)

data class BucketListState(
  val loading: Boolean = true,
  val buckets: List<Bucket> = emptyList(),
) {
  val groups: List<BucketGroup> = groupBuckets(buckets)
}

// Standalone buckets come first because an untitled group following a section would read as part of it.
fun groupBuckets(buckets: List<Bucket>): List<BucketGroup> {
  val (shared, standalone) = buckets.partition { it.shared }

  val sections = shared.groupBy { it.configId }.map { (configId, config) ->
    val first = config.first()

    BucketGroup("config-$configId", first.displayName.ifBlank { Endpoint.host(first.connection.endpoint) }, config)
  }

  return listOfNotNull(standalone.takeIf { it.isNotEmpty() }?.let { BucketGroup("standalone", null, it) }) + sections
}

@HiltViewModel
class BucketListViewModel @Inject constructor(
  private val repository: BucketRepository,
) : ViewModel() {
  val state: StateFlow<BucketListState> = repository.observeAll()
    .map { BucketListState(loading = false, buckets = it) }
    .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), BucketListState())

  fun delete(bucket: Bucket) {
    viewModelScope.launch {
      repository.delete(bucket.id)
    }
  }
}
