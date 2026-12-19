package com.github.apognu.s3delver.feature.buckets.editor

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.KeyboardActionHandler
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.TextObfuscationMode
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.NetworkCheck
import androidx.compose.material.icons.rounded.TravelExplore
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.InputChipDefaults
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedSecureTextField
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import com.github.apognu.s3delver.R
import com.github.apognu.s3delver.data.s3.S3Failure
import com.github.apognu.s3delver.navigation.BucketEditor
import com.github.apognu.s3delver.ui.DenseButton
import com.github.apognu.s3delver.ui.DenseButtonStyle
import com.github.apognu.s3delver.ui.text
import com.github.apognu.s3delver.ui.theme.S3DelverTheme

@Composable
fun BucketEditorScreen(
  route: BucketEditor,
  onBack: () -> Unit,
  viewModel: BucketEditorViewModel = hiltViewModel<BucketEditorViewModel, BucketEditorViewModel.Factory>(
    creationCallback = { it.create(route) },
  ),
) {
  val state = viewModel.state

  LaunchedEffect(state.saved) {
    if (state.saved) {
      onBack()
    }
  }

  BucketEditorContent(
    state = state,
    fields = viewModel.fields,
    onBack = onBack,
    onTest = viewModel::testConnection,
    onDiscover = viewModel::discoverBuckets,
    onSelectBuckets = viewModel::selectDiscoveredBuckets,
    onAddBucket = viewModel::addBucket,
    onRemoveBucket = viewModel::removeBucket,
    onSave = viewModel::save,
  )
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun BucketEditorContent(
  state: BucketEditorState,
  fields: BucketEditorFields,
  onBack: () -> Unit,
  onTest: () -> Unit,
  onDiscover: () -> Unit,
  onSelectBuckets: (List<String>?) -> Unit,
  onAddBucket: () -> Unit,
  onRemoveBucket: (String) -> Unit,
  onSave: () -> Unit,
) {
  val title = when (state.mode) {
    EditorMode.New -> R.string.bucket_editor_new_title
    EditorMode.Edit -> R.string.bucket_editor_edit_title
    EditorMode.Duplicate -> R.string.bucket_editor_duplicate_title
  }

  Scaffold(
    topBar = {
      TopAppBar(
        title = { Text(stringResource(title)) },
        navigationIcon = {
          IconButton(onClick = onBack) {
            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = stringResource(R.string.action_back))
          }
        },
        actions = {
          DenseButton(
            text = stringResource(R.string.action_save),
            onClick = onSave,
            enabled = !state.loading && !state.saving,
            modifier = Modifier.padding(end = 8.dp),
          )
        },
      )
    },
  ) { padding ->
    if (state.loading) {
      Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
        LoadingIndicator()
      }
    } else {
      BucketFormFields(
        state = state,
        fields = fields,
        onTest = onTest,
        onDiscover = onDiscover,
        onAddBucket = onAddBucket,
        onRemoveBucket = onRemoveBucket,
        onSave = onSave,
        modifier = Modifier
          .fillMaxSize()
          .padding(padding)
          .consumeWindowInsets(padding)
          .imePadding(),
      )
    }
  }

  state.discoveredBuckets?.let { buckets ->
    DiscoveredBucketsSheet(buckets = buckets, initial = fields.buckets, onSelect = onSelectBuckets)
  }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun BucketFormFields(
  state: BucketEditorState,
  fields: BucketEditorFields,
  onTest: () -> Unit,
  onDiscover: () -> Unit,
  onAddBucket: () -> Unit,
  onRemoveBucket: (String) -> Unit,
  onSave: () -> Unit,
  modifier: Modifier = Modifier,
) {
  var secretVisible by rememberSaveable { mutableStateOf(false) }

  Column(
    modifier = modifier
      .verticalScroll(rememberScrollState())
      .padding(horizontal = 16.dp, vertical = 8.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    SectionHeader(R.string.bucket_editor_section_connection)

    FormTextField(
      state = fields.endpoint,
      label = R.string.bucket_editor_endpoint,
      placeholder = R.string.bucket_editor_endpoint_hint,
      error = state.errors[FormField.Endpoint],
      keyboardType = KeyboardType.Uri,
    )

    FormTextField(
      state = fields.region,
      label = R.string.bucket_editor_region,
      error = state.errors[FormField.Region],
    )

    ListItem(
      checked = fields.pathStyle,
      onCheckedChange = { fields.pathStyle = it },
      supportingContent = { Text(stringResource(R.string.bucket_editor_path_style_body)) },
      trailingContent = { Switch(checked = fields.pathStyle, onCheckedChange = null) },
      colors = ListItemDefaults.colors(
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        selectedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        selectedContentColor = MaterialTheme.colorScheme.onSurface,
        selectedSupportingContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
        selectedTrailingContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
      ),
      shapes = ListItemDefaults.segmentedShapes(index = 0, count = 1),
    ) {
      Text(stringResource(R.string.bucket_editor_path_style))
    }

    SectionHeader(R.string.bucket_editor_section_credentials)

    FormTextField(
      state = fields.accessKey,
      label = R.string.bucket_editor_access_key,
      error = state.errors[FormField.AccessKey],
    )

    OutlinedSecureTextField(
      state = fields.secretKey,
      label = { Text(stringResource(R.string.bucket_editor_secret_key)) },
      supportingText = state.errors[FormField.SecretKey]?.let { { Text(errorText(it)) } },
      isError = state.errors[FormField.SecretKey] != null,
      textObfuscationMode = if (secretVisible) TextObfuscationMode.Visible else TextObfuscationMode.RevealLastTyped,
      keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
      trailingIcon = {
        IconButton(onClick = { secretVisible = !secretVisible }) {
          Icon(
            imageVector = if (secretVisible) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
            contentDescription = stringResource(if (secretVisible) R.string.bucket_editor_secret_hide else R.string.bucket_editor_secret_show),
          )
        }
      },
      modifier = Modifier.fillMaxWidth(),
    )

    SectionHeader(R.string.bucket_editor_section_bucket)

    val multiple = fields.allBuckets.size > 1

    FormTextField(
      state = fields.bucket,
      label = R.string.bucket_editor_bucket,
      error = state.errors[FormField.Bucket],
      supporting = if (multiple) R.string.bucket_editor_bucket_multiple else R.string.bucket_editor_bucket_supporting,
      onKeyboardAction = { performDefaultAction ->
        if (fields.bucket.text.isBlank()) performDefaultAction() else onAddBucket()
      },
      trailingIcon = {
        Row {
          if (fields.bucket.text.isNotBlank()) {
            IconButton(onClick = onAddBucket) {
              Icon(Icons.Rounded.Add, contentDescription = stringResource(R.string.bucket_editor_add_bucket))
            }
          }

          if (state.probe == ProbeStatus.Discovering) {
            Box(Modifier.size(48.dp), contentAlignment = Alignment.Center) {
              CircularProgressIndicator(Modifier.size(24.dp), strokeWidth = 2.dp)
            }
          } else {
            IconButton(onClick = onDiscover, enabled = !state.probing) {
              Icon(Icons.Rounded.TravelExplore, contentDescription = stringResource(R.string.bucket_editor_discover))
            }
          }
        }
      },
    )

    AnimatedVisibility(
      visible = fields.buckets.isNotEmpty(),
      enter = fadeIn() + expandVertically(),
      exit = fadeOut() + shrinkVertically(),
    ) {
      FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        fields.buckets.forEach { name ->
          InputChip(
            selected = false,
            onClick = { onRemoveBucket(name) },
            label = { Text(name) },
            leadingIcon = { Icon(Icons.Rounded.Inventory2, contentDescription = null, modifier = Modifier.size(InputChipDefaults.AvatarSize)) },
            trailingIcon = {
              Icon(
                imageVector = Icons.Rounded.Close,
                contentDescription = stringResource(R.string.bucket_editor_remove_bucket, name),
                modifier = Modifier.size(InputChipDefaults.IconSize),
              )
            },
          )
        }
      }
    }

    FormTextField(
      state = fields.rootPrefix,
      label = R.string.bucket_editor_root_prefix,
      supporting = R.string.bucket_editor_root_prefix_supporting,
    )

    FormTextField(
      state = fields.displayName,
      label = R.string.bucket_editor_display_name,
      supportingText = if (multiple) {
        stringResource(R.string.bucket_editor_display_name_multiple)
      } else {
        stringResource(R.string.bucket_editor_display_name_supporting)
      },
      capitalization = KeyboardCapitalization.Sentences,
      imeAction = ImeAction.Done,
      onKeyboardAction = { onSave() },
    )

    Spacer(Modifier.size(4.dp))

    DenseButton(
      text = stringResource(if (state.probe == ProbeStatus.Testing) R.string.bucket_editor_testing else R.string.bucket_editor_test),
      onClick = onTest,
      icon = Icons.Rounded.NetworkCheck,
      style = DenseButtonStyle.Outlined,
      enabled = !state.probing,
      loading = state.probe == ProbeStatus.Testing,
      modifier = Modifier.fillMaxWidth(),
    )

    val result = state.probe.takeIf { it is ProbeStatus.Succeeded || it is ProbeStatus.Failed }

    // Keeps the previous result while a new test runs, so the card does not collapse and expand again.
    var shownResult by remember { mutableStateOf(result) }

    if (result != null || state.probe == ProbeStatus.Idle) {
      shownResult = result
    }

    AnimatedVisibility(
      visible = shownResult != null,
      enter = fadeIn(MaterialTheme.motionScheme.defaultEffectsSpec()) + expandVertically(MaterialTheme.motionScheme.defaultEffectsSpec()),
      exit = fadeOut(MaterialTheme.motionScheme.fastEffectsSpec()) + shrinkVertically(MaterialTheme.motionScheme.defaultEffectsSpec()),
    ) {
      when (val probe = shownResult) {
        is ProbeStatus.Succeeded -> ProbeCard(
          icon = Icons.Rounded.CheckCircle,
          title = stringResource(R.string.bucket_editor_test_success),
          body = pluralStringResource(R.plurals.bucket_editor_test_success_body, probe.count, probe.count),
          success = true,
        )

        is ProbeStatus.Failed -> ProbeCard(
          icon = Icons.Rounded.ErrorOutline,
          title = stringResource(R.string.bucket_editor_test_failure),
          body = probe.bucket?.let { stringResource(R.string.bucket_editor_test_failure_bucket, it, probe.failure.text()) } ?: probe.failure.text(),
          success = false,
        )

        else -> Unit
      }
    }

    Spacer(Modifier.size(16.dp))
  }
}

@Composable
private fun SectionHeader(text: Int) {
  Text(
    text = stringResource(text),
    style = MaterialTheme.typography.titleSmall,
    color = MaterialTheme.colorScheme.primary,
    modifier = Modifier.padding(top = 12.dp),
  )
}

@Composable
private fun FormTextField(
  state: TextFieldState,
  label: Int,
  error: FormError? = null,
  placeholder: Int? = null,
  supporting: Int? = null,
  supportingText: String? = supporting?.let { stringResource(it) },
  keyboardType: KeyboardType = KeyboardType.Ascii,
  capitalization: KeyboardCapitalization = KeyboardCapitalization.None,
  imeAction: ImeAction = ImeAction.Next,
  onKeyboardAction: KeyboardActionHandler? = null,
  trailingIcon: (@Composable () -> Unit)? = null,
) {
  val supportingLine = error?.let { errorText(it) } ?: supportingText

  OutlinedTextField(
    state = state,
    label = { Text(stringResource(label)) },
    placeholder = placeholder?.let { { Text(stringResource(it)) } },
    supportingText = supportingLine?.let { { Text(it) } },
    isError = error != null,
    lineLimits = TextFieldLineLimits.SingleLine,
    trailingIcon = trailingIcon,
    keyboardOptions = KeyboardOptions(
      keyboardType = keyboardType,
      capitalization = capitalization,
      autoCorrectEnabled = false,
      imeAction = imeAction,
    ),
    onKeyboardAction = onKeyboardAction,
    modifier = Modifier.fillMaxWidth(),
  )
}

@Composable
private fun errorText(error: FormError): String = when (error) {
  FormError.Required -> stringResource(R.string.error_required)
  FormError.InvalidEndpoint -> stringResource(R.string.error_invalid_endpoint)
  FormError.InvalidBucket -> stringResource(R.string.error_invalid_bucket)
}

@Composable
private fun ProbeCard(icon: ImageVector, title: String, body: String, success: Boolean) {
  val colors = if (success) {
    CardDefaults.cardColors(
      containerColor = MaterialTheme.colorScheme.tertiaryContainer,
      contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
    )
  } else {
    CardDefaults.cardColors(
      containerColor = MaterialTheme.colorScheme.errorContainer,
      contentColor = MaterialTheme.colorScheme.onErrorContainer,
    )
  }

  Card(colors = colors, modifier = Modifier.fillMaxWidth()) {
    Row(Modifier.padding(16.dp), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
      Icon(icon, contentDescription = null)

      Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(title, style = MaterialTheme.typography.titleSmall)
        Text(body, style = MaterialTheme.typography.bodyMedium)
      }
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun DiscoveredBucketsSheet(buckets: List<String>, initial: List<String>, onSelect: (List<String>?) -> Unit) {
  var selected by remember { mutableStateOf(initial.filter { it in buckets }.toSet()) }

  ModalBottomSheet(onDismissRequest = { onSelect(null) }) {
    Text(
      text = stringResource(R.string.bucket_editor_discover_title),
      style = MaterialTheme.typography.titleLarge,
      modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp),
    )

    if (buckets.isEmpty()) {
      Text(
        text = stringResource(R.string.bucket_editor_discover_empty),
        style = MaterialTheme.typography.bodyLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(24.dp),
      )
    } else {
      LazyColumn(Modifier.weight(1f, fill = false)) {
        items(buckets) { bucket ->
          ListItem(
            checked = bucket in selected,
            onCheckedChange = { selected = if (it) selected + bucket else selected - bucket },
            leadingContent = { Checkbox(checked = bucket in selected, onCheckedChange = null) },
            colors = ListItemDefaults.colors(
              containerColor = Color.Transparent,
              selectedContainerColor = Color.Transparent,
              selectedContentColor = MaterialTheme.colorScheme.onSurface,
            ),
          ) {
            Text(bucket)
          }
        }
      }

      Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
        modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 16.dp),
      ) {
        TextButton(onClick = { onSelect(null) }) {
          Text(stringResource(R.string.action_cancel))
        }

        Button(onClick = { onSelect(buckets.filter { it in selected }) }) {
          Text(stringResource(R.string.action_done))
        }
      }
    }
  }
}

@Preview(showBackground = true, heightDp = 1100)
@Composable
private fun BucketEditorPreview() {
  val fields = remember {
    BucketEditorFields().apply {
      endpoint.setTextAndPlaceCursorAtEnd("http://s3.dev.lan:7070")
      accessKey.setTextAndPlaceCursorAtEnd("s3delver")
      buckets.addAll(listOf("photos", "backups"))
    }
  }

  S3DelverTheme(dynamicColor = false) {
    BucketEditorContent(
      state = BucketEditorState(
        mode = EditorMode.New,
        errors = mapOf(FormField.SecretKey to FormError.Required),
        probe = ProbeStatus.Failed(S3Failure.InvalidCredentials),
      ),
      fields = fields,
      onBack = {},
      onTest = {},
      onDiscover = {},
      onSelectBuckets = {},
      onAddBucket = {},
      onRemoveBucket = {},
      onSave = {},
    )
  }
}
