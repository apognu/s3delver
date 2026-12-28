package com.github.apognu.s3delver.feature.transfers

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.github.apognu.s3delver.data.buckets.BucketRepository
import com.github.apognu.s3delver.data.transfers.Transfer
import com.github.apognu.s3delver.data.transfers.TransferRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.UUID
import javax.inject.Inject

data class TransfersState(
  val loading: Boolean = true,
  val active: List<Transfer> = emptyList(),
  val finished: List<Transfer> = emptyList(),
  val bucketTitles: Map<Long, String> = emptyMap(),
)

@HiltViewModel
class TransfersViewModel @Inject constructor(
  buckets: BucketRepository,
  private val transfers: TransferRepository,
) : ViewModel() {
  val state: StateFlow<TransfersState> = combine(transfers.observe(), buckets.observeAll()) { transfers, buckets ->
    val (active, finished) = transfers.partition { it.status.active }

    TransfersState(
      loading = false,
      active = active,
      finished = finished,
      bucketTitles = buckets.associate { it.id to it.title },
    )
  }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), TransfersState())

  fun cancel(id: UUID) = transfers.cancel(id)

  fun retry(id: UUID) {
    viewModelScope.launch { transfers.retry(id) }
  }

  fun replace(id: UUID) {
    viewModelScope.launch { transfers.retry(id, overwrite = true) }
  }

  fun clearFinished() {
    viewModelScope.launch { transfers.clearFinished() }
  }
}
