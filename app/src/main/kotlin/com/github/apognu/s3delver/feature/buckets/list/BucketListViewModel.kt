package com.github.apognu.s3delver.feature.buckets.list

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.github.apognu.s3delver.data.buckets.Bucket
import com.github.apognu.s3delver.data.buckets.BucketRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class BucketListState(
  val loading: Boolean = true,
  val buckets: List<Bucket> = emptyList(),
)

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
