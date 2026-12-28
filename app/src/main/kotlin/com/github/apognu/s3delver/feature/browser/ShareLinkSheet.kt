package com.github.apognu.s3delver.feature.browser

import android.content.ClipData
import android.content.ClipDescription
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.PersistableBundle
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.EaseInOutCubic
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Upload
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalIconToggleButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.ToggleButtonDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.github.apognu.s3delver.R
import com.github.apognu.s3delver.data.s3.ExpiryPreset
import com.github.apognu.s3delver.data.s3.ExpiryUnit
import com.github.apognu.s3delver.data.s3.PresignMethod
import com.github.apognu.s3delver.data.s3.S3Failure
import com.github.apognu.s3delver.data.s3.customExpiry
import com.github.apognu.s3delver.data.s3.toExpiryParts
import com.github.apognu.s3delver.ui.DenseButton
import com.github.apognu.s3delver.ui.DenseButtonStyle
import com.github.apognu.s3delver.ui.QrCode
import com.github.apognu.s3delver.ui.rememberQrCode
import com.github.apognu.s3delver.ui.text
import com.github.apognu.s3delver.ui.theme.S3DelverTheme
import kotlinx.coroutines.launch
import kotlin.time.Duration

private const val QR_DURATION = 350

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ShareLinkSheet(
  state: ShareLinkState,
  canUpload: Boolean,
  onMethodChange: (PresignMethod) -> Unit,
  onExpiryChange: (Duration) -> Unit,
  onDismiss: () -> Unit,
) {
  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
  ) {
    ShareLinkContent(
      state = state,
      canUpload = canUpload,
      onMethodChange = onMethodChange,
      onExpiryChange = onExpiryChange,
    )
  }
}

@Composable
fun ShareLinkContent(
  state: ShareLinkState,
  canUpload: Boolean,
  onMethodChange: (PresignMethod) -> Unit,
  onExpiryChange: (Duration) -> Unit,
) {
  var customizing by rememberSaveable { mutableStateOf(false) }
  var showQr by rememberSaveable { mutableStateOf(false) }

  // Signing is local and near-instant, so the previous link stays in place instead of flashing a loading state.
  var shown by remember { mutableStateOf(state.url to state.expiresAt) }

  if (state.url != null) {
    shown = state.url to state.expiresAt
  }

  val (url, expiresAt) = shown

  // Encoded ahead of time so that the reveal animation does not start with a slow frame.
  val qrCode = rememberQrCode(url)

  Column(
    modifier = Modifier
      .fillMaxWidth()
      .verticalScroll(rememberScrollState())
      .padding(start = 24.dp, end = 24.dp, bottom = 24.dp),
  ) {
    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
      Row(verticalAlignment = Alignment.CenterVertically) {
        EntryIcon(
          icon = Icons.Rounded.Link,
          containerColor = MaterialTheme.colorScheme.tertiaryContainer,
          contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
          size = 56.dp,
        )

        Spacer(Modifier.width(16.dp))

        Column(Modifier.weight(1f)) {
          Text(
            text = stringResource(if (state.method == PresignMethod.Get) R.string.share_link_download_title else R.string.share_link_upload_title),
            style = MaterialTheme.typography.titleLarge,
          )

          Text(
            text = state.name,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.MiddleEllipsis,
          )
        }
      }

      if (state.existing && canUpload) {
        MethodToggle(method = state.method, onMethodChange = onMethodChange)
      }

      Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
          text = stringResource(R.string.share_link_expiry),
          style = MaterialTheme.typography.titleSmall,
          color = MaterialTheme.colorScheme.primary,
        )

        ExpiryChips(expiry = state.expiry, onExpiryChange = onExpiryChange, onCustomize = { customizing = true })
      }

      LinkCard(url = url, expiresAt = expiresAt, error = state.error, stale = state.url == null)

      Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        CopyButton(url = url, modifier = Modifier.weight(1f))
        ShareButton(url = url, name = state.name, modifier = Modifier.weight(1f))

        FilledTonalIconToggleButton(checked = showQr, onCheckedChange = { showQr = it }, enabled = url != null) {
          Icon(Icons.Rounded.QrCode2, contentDescription = stringResource(R.string.share_link_qr))
        }
      }
    }

    AnimatedVisibility(
      visible = showQr && qrCode != null,
      enter = expandVertically(tween(QR_DURATION, easing = EaseInOutCubic), expandFrom = Alignment.Top) + fadeIn(tween(QR_DURATION / 2, delayMillis = QR_DURATION / 3)),
      exit = shrinkVertically(tween(QR_DURATION, easing = EaseInOutCubic), shrinkTowards = Alignment.Top) + fadeOut(tween(QR_DURATION / 3)),
    ) {
      if (qrCode != null) {
        // The gap lives inside the animated content so that it grows with the code instead of popping in.
        Box(
          contentAlignment = Alignment.Center,
          modifier = Modifier
            .fillMaxWidth()
            .padding(top = 16.dp),
        ) {
          QrCode(
            bitmap = qrCode,
            contentDescription = stringResource(R.string.share_link_qr),
            modifier = Modifier
              .size(260.dp)
              .background(Color.White, RoundedCornerShape(24.dp))
              .padding(20.dp),
          )
        }
      }
    }
  }

  if (customizing) {
    CustomExpiryDialog(
      initial = state.expiry,
      onConfirm = {
        customizing = false
        onExpiryChange(it)
      },
      onDismiss = { customizing = false },
    )
  }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun MethodToggle(method: PresignMethod, onMethodChange: (PresignMethod) -> Unit) {
  val options = listOf(
    Triple(PresignMethod.Get, Icons.Rounded.Download, R.string.share_link_method_download),
    Triple(PresignMethod.Put, Icons.Rounded.Upload, R.string.share_link_method_upload),
  )

  Row(horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween)) {
    options.forEachIndexed { index, (option, icon, label) ->
      ToggleButton(
        checked = method == option,
        onCheckedChange = { onMethodChange(option) },
        shapes = if (index == 0) ButtonGroupDefaults.connectedLeadingButtonShapes() else ButtonGroupDefaults.connectedTrailingButtonShapes(),
        modifier = Modifier.weight(1f),
      ) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(ToggleButtonDefaults.IconSize))
        Spacer(Modifier.width(ToggleButtonDefaults.IconSpacing))
        Text(stringResource(label))
      }
    }
  }
}

@Composable
private fun ExpiryChips(expiry: Duration, onExpiryChange: (Duration) -> Unit, onCustomize: () -> Unit) {
  val custom = ExpiryPreset.entries.none { it.duration == expiry }

  FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
    ExpiryPreset.entries.forEach { preset ->
      FilterChip(
        selected = preset.duration == expiry,
        onClick = { onExpiryChange(preset.duration) },
        label = { Text(expiryLabel(preset.duration)) },
      )
    }

    FilterChip(
      selected = custom,
      onClick = onCustomize,
      label = { Text(if (custom) expiryLabel(expiry) else stringResource(R.string.share_link_custom)) },
    )
  }
}

@Composable
private fun LinkCard(url: String?, expiresAt: Long?, error: S3Failure?, stale: Boolean) {
  val context = LocalContext.current
  val alpha by animateFloatAsState(if (stale) 0.38f else 1f, MaterialTheme.motionScheme.fastEffectsSpec(), label = "link")

  Surface(
    color = MaterialTheme.colorScheme.surfaceContainerHigh,
    shape = MaterialTheme.shapes.large,
    modifier = Modifier.fillMaxWidth(),
  ) {
    Column(
      verticalArrangement = Arrangement.spacedBy(8.dp),
      modifier = Modifier
        .padding(16.dp)
        .graphicsLayer { this.alpha = alpha },
    ) {
      Text(
        text = error?.text() ?: url.orEmpty(),
        style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
        color = if (error != null) MaterialTheme.colorScheme.error else Color.Unspecified,
        minLines = 4,
        maxLines = 4,
        overflow = TextOverflow.Ellipsis,
      )

      Text(
        text = expiresAt?.takeIf { error == null }?.let { stringResource(R.string.share_link_expires, formatDate(context, it)) }.orEmpty(),
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 1,
      )
    }
  }
}

@Composable
private fun CopyButton(url: String?, modifier: Modifier = Modifier) {
  val context = LocalContext.current
  val clipboard = LocalClipboard.current
  val scope = rememberCoroutineScope()
  val label = stringResource(R.string.share_link_clip_label)

  DenseButton(
    text = stringResource(R.string.share_link_copy),
    icon = Icons.Rounded.ContentCopy,
    onClick = {
      if (url != null) {
        scope.launch { clipboard.setClipEntry(ClipEntry(sensitiveClip(label, url))) }

        // Android 13 and later confirm clipboard writes on their own.
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
          Toast.makeText(context, R.string.share_link_copied, Toast.LENGTH_SHORT).show()
        }
      }
    },
    enabled = url != null,
    modifier = modifier,
  )
}

@Composable
private fun ShareButton(url: String?, name: String, modifier: Modifier = Modifier) {
  val context = LocalContext.current
  val title = stringResource(R.string.share_link_share_title, name)

  DenseButton(
    text = stringResource(R.string.share_link_share),
    onClick = { url?.let { context.shareText(it, title) } },
    icon = Icons.Rounded.Share,
    style = DenseButtonStyle.Tonal,
    enabled = url != null,
    modifier = modifier,
  )
}

@Composable
private fun CustomExpiryDialog(initial: Duration, onConfirm: (Duration) -> Unit, onDismiss: () -> Unit) {
  val (initialAmount, initialUnit) = initial.toExpiryParts()
  val amount = rememberTextFieldState(initialAmount.toString())
  var unit by rememberSaveable { mutableStateOf(initialUnit) }
  val expiry = customExpiry(amount.text.toString(), unit)

  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text(stringResource(R.string.share_link_custom_title)) },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        OutlinedTextField(
          state = amount,
          label = { Text(stringResource(R.string.share_link_custom_amount)) },
          isError = expiry == null,
          supportingText = { Text(stringResource(R.string.share_link_custom_supporting)) },
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
          lineLimits = TextFieldLineLimits.SingleLine,
          modifier = Modifier.fillMaxWidth(),
        )

        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          ExpiryUnit.entries.forEach { option ->
            FilterChip(
              selected = unit == option,
              onClick = { unit = option },
              label = { Text(stringResource(option.label)) },
            )
          }
        }
      }
    },
    confirmButton = {
      TextButton(onClick = { expiry?.let(onConfirm) }, enabled = expiry != null) {
        Text(stringResource(R.string.action_done))
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) {
        Text(stringResource(R.string.action_cancel))
      }
    },
  )
}

@Composable
internal fun expiryLabel(duration: Duration): String {
  val (amount, unit) = duration.toExpiryParts()

  val plural = when (unit) {
    ExpiryUnit.Minutes -> R.plurals.share_link_minutes
    ExpiryUnit.Hours -> R.plurals.share_link_hours
    ExpiryUnit.Days -> R.plurals.share_link_days
  }

  return pluralStringResource(plural, amount, amount)
}

private val ExpiryUnit.label: Int
  get() = when (this) {
    ExpiryUnit.Minutes -> R.string.share_link_unit_minutes
    ExpiryUnit.Hours -> R.string.share_link_unit_hours
    ExpiryUnit.Days -> R.string.share_link_unit_days
  }

// Presigned URLs grant access on their own, so keyboards and clipboard previews should not surface them.
private fun sensitiveClip(label: String, url: String): ClipData = ClipData.newPlainText(label, url).apply {
  description.extras = PersistableBundle().apply {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
      putBoolean(ClipDescription.EXTRA_IS_SENSITIVE, true)
    } else {
      putBoolean("android.content.extra.IS_SENSITIVE", true)
    }
  }
}

private fun Context.shareText(text: String, title: String) {
  val send = Intent(Intent.ACTION_SEND)
    .setType("text/plain")
    .putExtra(Intent.EXTRA_TEXT, text)

  startActivity(Intent.createChooser(send, title))
}

@Preview(showBackground = true, heightDp = 900)
@Composable
private fun ShareLinkPreview() {
  S3DelverTheme(dynamicColor = false) {
    Surface {
      ShareLinkContent(
        canUpload = true,
        state = ShareLinkState(
          path = "warehouse/cover.png",
          existing = true,
          method = PresignMethod.Get,
          expiry = ExpiryPreset.Hour.duration,
          url = "https://s3.example.com/photos/warehouse/cover.png?X-Amz-Algorithm=AWS4-HMAC-SHA256&X-Amz-Expires=3600",
          expiresAt = 1_766_000_000_000,
        ),
        onMethodChange = {},
        onExpiryChange = {},
      )
    }
  }
}
