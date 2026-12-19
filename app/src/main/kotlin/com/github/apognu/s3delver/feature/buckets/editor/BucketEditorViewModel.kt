package com.github.apognu.s3delver.feature.buckets.editor

import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.github.apognu.s3delver.data.buckets.BucketRepository
import com.github.apognu.s3delver.data.s3.BucketProbe
import com.github.apognu.s3delver.data.s3.Prefix
import com.github.apognu.s3delver.data.s3.S3Failure
import com.github.apognu.s3delver.data.s3.S3Result
import com.github.apognu.s3delver.navigation.BucketEditor
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch

enum class EditorMode {
  New,
  Edit,
  Duplicate,
}

sealed interface ProbeStatus {
  data object Idle : ProbeStatus
  data object Testing : ProbeStatus
  data object Discovering : ProbeStatus
  data object Succeeded : ProbeStatus
  data class Failed(val failure: S3Failure) : ProbeStatus
}

data class BucketEditorState(
  val mode: EditorMode,
  val loading: Boolean = false,
  val errors: Map<FormField, FormError> = emptyMap(),
  val probe: ProbeStatus = ProbeStatus.Idle,
  val discoveredBuckets: List<String>? = null,
  val saving: Boolean = false,
  val saved: Boolean = false,
) {
  val probing: Boolean
    get() = probe == ProbeStatus.Testing || probe == ProbeStatus.Discovering
}

@HiltViewModel(assistedFactory = BucketEditorViewModel.Factory::class)
class BucketEditorViewModel @AssistedInject constructor(
  @Assisted private val route: BucketEditor,
  private val repository: BucketRepository,
  private val probe: BucketProbe,
) : ViewModel() {
  @AssistedFactory
  interface Factory {
    fun create(route: BucketEditor): BucketEditorViewModel
  }

  private val mode = when {
    route.bucketId == null -> EditorMode.New
    route.duplicate -> EditorMode.Duplicate
    else -> EditorMode.Edit
  }

  private val savedId = if (mode == EditorMode.Edit) route.bucketId ?: 0 else 0

  private var probeJob: Job? = null

  val fields = BucketEditorFields()

  var state by mutableStateOf(BucketEditorState(mode = mode, loading = route.bucketId != null))
    private set

  init {
    route.bucketId?.let { id ->
      viewModelScope.launch {
        repository.get(id)?.let { fields.load(it.toForm()) }

        state = state.copy(loading = false)
      }
    }

    fields.validated.forEach { (field, text) ->
      viewModelScope.launch {
        snapshotFlow { text.text.toString() }.drop(1).collect { onEdited(field) }
      }
    }

    viewModelScope.launch {
      snapshotFlow { fields.toForm() }.drop(1).collect { onEdited(null) }
    }
  }

  fun testConnection() {
    if (!validate(ALL_FIELDS)) {
      return
    }

    val form = fields.toForm()

    runProbe(ProbeStatus.Testing) {
      val result = probe.test(form.toConnection(), form.bucket.trim(), Prefix.normalize(form.rootPrefix))

      state = state.copy(
        probe = when (result) {
          is S3Result.Success -> ProbeStatus.Succeeded
          is S3Result.Failure -> ProbeStatus.Failed(result.failure)
        },
      )
    }
  }

  fun discoverBuckets() {
    if (!validate(CONNECTION_FIELDS)) {
      return
    }

    val connection = fields.toForm().toConnection()

    runProbe(ProbeStatus.Discovering) {
      state = when (val result = probe.listBuckets(connection)) {
        is S3Result.Success -> state.copy(probe = ProbeStatus.Idle, discoveredBuckets = result.value)
        is S3Result.Failure -> state.copy(probe = ProbeStatus.Failed(result.failure))
      }
    }
  }

  fun selectDiscoveredBucket(name: String?) {
    state = state.copy(discoveredBuckets = null)

    name?.let { fields.bucket.setTextAndPlaceCursorAtEnd(it) }
  }

  fun save() {
    if (!validate(ALL_FIELDS) || state.saving) {
      return
    }

    val bucket = fields.toForm().toBucket(savedId)

    state = state.copy(saving = true)

    viewModelScope.launch {
      repository.save(bucket)

      state = state.copy(saving = false, saved = true)
    }
  }

  private fun onEdited(field: FormField?) {
    state = state.copy(
      errors = if (field == null) state.errors else state.errors - field,
      probe = if (state.probing) state.probe else ProbeStatus.Idle,
    )
  }

  private fun validate(fields: Set<FormField>): Boolean {
    val errors = this.fields.toForm().validate(fields)

    state = state.copy(errors = errors)

    return errors.isEmpty()
  }

  private fun runProbe(status: ProbeStatus, block: suspend () -> Unit) {
    probeJob?.cancel()

    state = state.copy(probe = status)
    probeJob = viewModelScope.launch { block() }
  }
}
