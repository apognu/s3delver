package com.github.apognu.s3delver.feature.buckets.list

import androidx.lifecycle.ViewModel
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class BucketListState(
  val buckets: List<String> = emptyList(),
)

@HiltViewModel
class BucketListViewModel @Inject constructor() : ViewModel() {
  private val _state = MutableStateFlow(BucketListState())
  val state: StateFlow<BucketListState> = _state.asStateFlow()
}
