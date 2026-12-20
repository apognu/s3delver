package com.github.apognu.s3delver.feature.buckets.editor

import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.KeyboardActionHandler
import androidx.compose.foundation.text.input.TextFieldDecorator
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material3.Icon
import androidx.compose.material3.InputChip
import androidx.compose.material3.InputChipDefaults
import androidx.compose.material3.LocalMinimumInteractiveComponentSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextFieldLabelPosition
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.github.apognu.s3delver.R

private val MIN_INPUT_WIDTH = 64.dp

// Every row is as tall as a chip, so the padding shrinks to keep the field at the standard 56dp with or without chips.
private val CONTENT_VERTICAL_PADDING = (OutlinedTextFieldDefaults.MinHeight - InputChipDefaults.Height) / 2

@Composable
fun BucketNamesField(
  state: TextFieldState,
  names: List<String>,
  label: String,
  onRemove: (String) -> Unit,
  modifier: Modifier = Modifier,
  supportingText: String? = null,
  isError: Boolean = false,
  onKeyboardAction: KeyboardActionHandler? = null,
  trailingIcon: (@Composable () -> Unit)? = null,
) {
  val interactionSource = remember { MutableInteractionSource() }
  val colors = MaterialTheme.colorScheme

  val decorator = OutlinedTextFieldDefaults.decorator(
    state = state,
    enabled = true,
    lineLimits = TextFieldLineLimits.SingleLine,
    outputTransformation = null,
    interactionSource = interactionSource,
    labelPosition = TextFieldLabelPosition.Cutout(isAlwaysMinimized = names.isNotEmpty()),
    label = { Text(label) },
    trailingIcon = trailingIcon,
    supportingText = supportingText?.let { { Text(it) } },
    isError = isError,
    contentPadding = OutlinedTextFieldDefaults.contentPadding(top = CONTENT_VERTICAL_PADDING, bottom = CONTENT_VERTICAL_PADDING),
  )

  BasicTextField(
    state = state,
    lineLimits = TextFieldLineLimits.SingleLine,
    textStyle = MaterialTheme.typography.bodyLarge.copy(color = colors.onSurface),
    cursorBrush = SolidColor(if (isError) colors.error else colors.primary),
    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Ascii, autoCorrectEnabled = false, imeAction = ImeAction.Next),
    onKeyboardAction = onKeyboardAction,
    interactionSource = interactionSource,
    modifier = modifier.fillMaxWidth(),
    decorator = TextFieldDecorator { innerTextField ->
      decorator.Decoration {
        FlowRow(
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalArrangement = Arrangement.spacedBy(8.dp),
          itemVerticalAlignment = Alignment.CenterVertically,
        ) {
          names.forEach { name ->
            BucketChip(name = name, onRemove = { onRemove(name) })
          }

          Box(
            modifier = Modifier.weight(1f).widthIn(min = MIN_INPUT_WIDTH).heightIn(min = InputChipDefaults.Height),
            contentAlignment = Alignment.CenterStart,
          ) {
            innerTextField()
          }
        }
      }
    },
  )
}

@Composable
private fun BucketChip(name: String, onRemove: () -> Unit) {
  // Chips sit inside the field's padding, so the full touch target would make every row much taller than the chip.
  CompositionLocalProvider(LocalMinimumInteractiveComponentSize provides Dp.Unspecified) {
    InputChip(
      selected = false,
      onClick = onRemove,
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
