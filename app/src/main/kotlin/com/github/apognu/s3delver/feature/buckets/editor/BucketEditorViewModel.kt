package com.github.apognu.s3delver.feature.buckets.editor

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
  data class Succeeded(val count: Int) : ProbeStatus
  data class Failed(val failure: S3Failure, val bucket: String? = null) : ProbeStatus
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

  private var configId = 0L
  private var probeJob: Job? = null

  // Text rewritten by a commit is not a user edit, and must not clear the error that commit reported.
  private var committedBucketText: String? = null

  val fields = BucketEditorFields()

  var state by mutableStateOf(BucketEditorState(mode = mode, loading = route.bucketId != null))
    private set

  init {
    route.bucketId?.let { id ->
      viewModelScope.launch {
        val config = repository.configOf(id)

        val buckets = if (mode == EditorMode.Duplicate) {
          config.filter { it.id == id }.map { if (it.shared) it.copy(displayName = "") else it }
        } else {
          config
        }

        if (mode == EditorMode.Edit) {
          configId = config.firstOrNull()?.configId ?: 0
        }

        buckets.toForm()?.let(fields::load)

        state = state.copy(loading = false)
      }
    }

    fields.validated.filterKeys { it != FormField.Bucket }.forEach { (field, text) ->
      viewModelScope.launch {
        snapshotFlow { text.text.toString() }.drop(1).collect { onEdited(field) }
      }
    }

    viewModelScope.launch {
      snapshotFlow { fields.buckets.toList() }.drop(1).collect { onEdited(FormField.Bucket) }
    }

    viewModelScope.launch {
      snapshotFlow { fields.bucket.text.toString() }.drop(1).collect { text ->
        if (text != committedBucketText) {
          onEdited(FormField.Bucket)
        }

        committedBucketText = null

        if (text.any { it in BUCKET_NAME_SEPARATORS }) {
          addBucket()
        }
      }
    }

    viewModelScope.launch {
      snapshotFlow { fields.toForm() }.drop(1).collect { onEdited(null) }
    }
  }

  fun addBucket() {
    val committed = fields.commitBucket()

    committedBucketText = fields.bucket.text.toString()

    if (!committed) {
      state = state.copy(errors = state.errors + (FormField.Bucket to FormError.InvalidBucket))
    }
  }

  fun removeBucket(name: String) {
    fields.buckets.remove(name)
  }

  fun testConnection() {
    if (!validate(ALL_FIELDS)) {
      return
    }

    val form = fields.toForm()
    val connection = form.toConnection()
    val prefix = Prefix.normalize(form.rootPrefix)

    runProbe(ProbeStatus.Testing) {
      val failure = form.buckets.firstNotNullOfOrNull { bucket ->
        (probe.test(connection, bucket, prefix) as? S3Result.Failure)?.let { ProbeStatus.Failed(it.failure, bucket.takeIf { form.buckets.size > 1 }) }
      }

      state = state.copy(probe = failure ?: ProbeStatus.Succeeded(form.buckets.size))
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

  fun selectDiscoveredBuckets(selected: List<String>?) {
    val discovered = state.discoveredBuckets.orEmpty().toSet()

    state = state.copy(discoveredBuckets = null)

    if (selected == null) {
      return
    }

    val kept = fields.buckets.filter { it !in discovered || it in selected }

    fields.buckets.clear()
    fields.buckets.addAll(kept + selected.filterNot { it in kept })
  }

  fun save() {
    if (!validate(ALL_FIELDS) || state.saving) {
      return
    }

    val buckets = fields.toForm().toBuckets()

    state = state.copy(saving = true)

    viewModelScope.launch {
      repository.saveConfig(configId, buckets)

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
