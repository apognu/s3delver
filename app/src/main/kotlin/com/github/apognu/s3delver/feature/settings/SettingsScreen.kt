package com.github.apognu.s3delver.feature.settings

import android.widget.Toast
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.Contrast
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Gavel
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockClock
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PhotoSizeSelectLarge
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LargeFlexibleTopAppBar
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemColors
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.ListItemShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.SliderState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.github.apognu.s3delver.R
import com.github.apognu.s3delver.data.prefs.LockDelay
import com.github.apognu.s3delver.data.prefs.MAX_PARALLEL_TRANSFERS
import com.github.apognu.s3delver.data.prefs.MIN_PARALLEL_TRANSFERS
import com.github.apognu.s3delver.data.prefs.Settings
import com.github.apognu.s3delver.data.prefs.THUMBNAIL_MAX_SIZES
import com.github.apognu.s3delver.data.prefs.TapAction
import com.github.apognu.s3delver.data.prefs.ThemeMode
import com.github.apognu.s3delver.data.prefs.ThumbnailMode
import com.github.apognu.s3delver.data.s3.ExpiryPreset
import com.github.apognu.s3delver.feature.browser.expiryLabel
import com.github.apognu.s3delver.feature.browser.formatSize
import com.github.apognu.s3delver.feature.lock.Authentication
import com.github.apognu.s3delver.feature.lock.authenticate
import com.github.apognu.s3delver.ui.theme.S3DelverTheme
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

private val LICENSES = listOf(
  "AndroidX & Jetpack Compose",
  "AWS SDK for Kotlin",
  "Coil",
  "Dagger & Hilt",
  "Kotlin & kotlinx",
  "OkHttp",
  "Smithy Kotlin",
  "ZXing",
)

@Composable
fun SettingsScreen(
  onBack: () -> Unit,
  viewModel: SettingsViewModel = hiltViewModel(),
) {
  val settings by viewModel.state.collectAsStateWithLifecycle()
  val cacheSize by viewModel.cacheSize.collectAsStateWithLifecycle()
  var lockAvailable by remember { mutableStateOf(viewModel.lockAvailable) }

  // A screen lock can be set up in the system settings before coming back here.
  LifecycleResumeEffect(viewModel) {
    lockAvailable = viewModel.lockAvailable
    onPauseOrDispose {}
  }

  SettingsContent(
    settings = settings,
    cacheSize = cacheSize,
    lockAvailable = lockAvailable,
    actions = viewModel,
    onBack = onBack,
  )
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun SettingsContent(
  settings: Settings,
  cacheSize: Long?,
  lockAvailable: Boolean,
  actions: SettingsActions,
  onBack: () -> Unit,
) {
  val context = LocalContext.current
  val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
  val scope = rememberCoroutineScope()
  val confirmation = stringResource(R.string.lock_confirm)
  var showLicenses by rememberSaveable { mutableStateOf(false) }

  val version = remember {
    runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName }.getOrNull().orEmpty()
  }

  Scaffold(
    modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
    topBar = {
      LargeFlexibleTopAppBar(
        title = { Text(stringResource(R.string.settings_title)) },
        navigationIcon = {
          IconButton(onClick = onBack) {
            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = stringResource(R.string.action_back))
          }
        },
        scrollBehavior = scrollBehavior,
      )
    },
  ) { padding ->
    LazyColumn(
      contentPadding = PaddingValues(
        start = 16.dp,
        end = 16.dp,
        top = padding.calculateTopPadding(),
        bottom = padding.calculateBottomPadding() + 24.dp,
      ),
      verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap),
    ) {
      section(R.string.settings_appearance, first = true)

      item {
        ListItem(
          leadingContent = { Icon(Icons.Rounded.DarkMode, contentDescription = null) },
          supportingContent = {
            ConnectedChoice(
              options = ThemeMode.entries,
              selected = settings.theme,
              label = { stringResource(it.label) },
              onSelect = actions::setTheme,
            )
          },
          shapes = ListItemDefaults.segmentedShapes(index = 0, count = 3),
          colors = settingsColors(),
        ) {
          Text(stringResource(R.string.settings_theme))
        }
      }

      item {
        SwitchItem(
          icon = Icons.Rounded.Palette,
          title = R.string.settings_dynamic_color,
          body = R.string.settings_dynamic_color_body,
          checked = settings.dynamicColor,
          onCheckedChange = actions::setDynamicColor,
          shapes = ListItemDefaults.segmentedShapes(index = 1, count = 3),
        )
      }

      item {
        SwitchItem(
          icon = Icons.Rounded.Contrast,
          title = R.string.settings_pure_black,
          body = R.string.settings_pure_black_body,
          checked = settings.pureBlack,
          enabled = settings.theme != ThemeMode.Light,
          onCheckedChange = actions::setPureBlack,
          shapes = ListItemDefaults.segmentedShapes(index = 2, count = 3),
        )
      }

      section(R.string.settings_transfers)

      item {
        SwitchItem(
          icon = Icons.Rounded.Wifi,
          title = R.string.settings_wifi_only,
          body = R.string.settings_wifi_only_body,
          checked = settings.wifiOnly,
          onCheckedChange = actions::setWifiOnly,
          shapes = ListItemDefaults.segmentedShapes(index = 0, count = 2),
        )
      }

      item {
        ListItem(
          leadingContent = { Icon(Icons.Rounded.SwapVert, contentDescription = null) },
          trailingContent = {
            Text(
              text = settings.parallelTransfers.toString(),
              style = MaterialTheme.typography.titleMedium,
            )
          },
          supportingContent = {
            CompactSlider(
              value = settings.parallelTransfers,
              range = MIN_PARALLEL_TRANSFERS..MAX_PARALLEL_TRANSFERS,
              onValueChange = actions::setParallelTransfers,
            )
          },
          shapes = ListItemDefaults.segmentedShapes(index = 1, count = 2),
          colors = settingsColors(),
        ) {
          Text(stringResource(R.string.settings_parallel_transfers))
        }
      }

      section(R.string.settings_browsing)

      item {
        ListItem(
          leadingContent = { Icon(Icons.Rounded.TouchApp, contentDescription = null) },
          supportingContent = {
            Column {
              Text(stringResource(R.string.settings_tap_action_body))

              ConnectedChoice(
                options = TapAction.entries,
                selected = settings.tapAction,
                label = { stringResource(it.label) },
                onSelect = actions::setTapAction,
              )
            }
          },
          shapes = ListItemDefaults.segmentedShapes(index = 0, count = 3),
          colors = settingsColors(),
        ) {
          Text(stringResource(R.string.settings_tap_action))
        }
      }

      item {
        SwitchItem(
          icon = Icons.Rounded.Visibility,
          title = R.string.settings_show_hidden,
          body = R.string.settings_show_hidden_body,
          checked = settings.showHidden,
          onCheckedChange = actions::setShowHidden,
          shapes = ListItemDefaults.segmentedShapes(index = 1, count = 3),
        )
      }

      item {
        ListItem(
          leadingContent = { Icon(Icons.Rounded.Timer, contentDescription = null) },
          supportingContent = {
            FlowRow(
              horizontalArrangement = Arrangement.spacedBy(8.dp),
              modifier = Modifier.padding(top = 4.dp),
            ) {
              ExpiryPreset.entries.forEach { preset ->
                FilterChip(
                  selected = settings.defaultExpiry == preset,
                  onClick = { actions.setDefaultExpiry(preset) },
                  label = { Text(expiryLabel(preset.duration)) },
                )
              }
            }
          },
          shapes = ListItemDefaults.segmentedShapes(index = 2, count = 3),
          colors = settingsColors(),
        ) {
          Text(stringResource(R.string.settings_default_expiry))
        }
      }

      section(R.string.settings_thumbnails)

      item {
        ListItem(
          leadingContent = { Icon(Icons.Rounded.Image, contentDescription = null) },
          supportingContent = {
            Column {
              Text(stringResource(R.string.settings_thumbnails_body))

              ConnectedChoice(
                options = ThumbnailMode.entries,
                selected = settings.thumbnails,
                label = { stringResource(it.label) },
                onSelect = actions::setThumbnails,
              )
            }
          },
          shapes = ListItemDefaults.segmentedShapes(index = 0, count = 3),
          colors = settingsColors(),
        ) {
          Text(stringResource(R.string.settings_thumbnails_show))
        }
      }

      item {
        ListItem(
          leadingContent = { Icon(Icons.Rounded.PhotoSizeSelectLarge, contentDescription = null) },
          supportingContent = {
            FlowRow(
              horizontalArrangement = Arrangement.spacedBy(8.dp),
              modifier = Modifier.padding(top = 4.dp),
            ) {
              THUMBNAIL_MAX_SIZES.forEach { megabytes ->
                FilterChip(
                  selected = settings.thumbnailMaxSize == megabytes,
                  onClick = { actions.setThumbnailMaxSize(megabytes) },
                  enabled = settings.thumbnails != ThumbnailMode.Never,
                  label = { Text(stringResource(R.string.settings_megabytes, megabytes)) },
                )
              }
            }
          },
          shapes = ListItemDefaults.segmentedShapes(index = 1, count = 3),
          colors = settingsColors(),
        ) {
          Text(stringResource(R.string.settings_thumbnails_max_size))
        }
      }

      item {
        ListItem(
          leadingContent = { Icon(Icons.Rounded.CleaningServices, contentDescription = null) },
          supportingContent = { Text(cacheSize?.let { formatSize(context, it) }.orEmpty()) },
          trailingContent = {
            TextButton(onClick = actions::clearImageCache, enabled = cacheSize != null && cacheSize > 0) {
              Text(stringResource(R.string.settings_image_cache_clear))
            }
          },
          shapes = ListItemDefaults.segmentedShapes(index = 2, count = 3),
          colors = settingsColors(),
        ) {
          Text(stringResource(R.string.settings_image_cache))
        }
      }

      section(R.string.settings_security)

      item {
        SwitchItem(
          icon = Icons.Rounded.Lock,
          title = R.string.settings_app_lock,
          body = if (lockAvailable) R.string.settings_app_lock_body else R.string.settings_app_lock_unavailable,
          checked = settings.appLock && lockAvailable,
          enabled = lockAvailable,
          onCheckedChange = { enabled ->
            scope.launch {
              when (val result = context.authenticate(confirmation)) {
                Authentication.Success -> actions.setAppLock(enabled)
                Authentication.Cancelled -> Unit
                is Authentication.Failed -> Toast.makeText(context, result.message, Toast.LENGTH_LONG).show()
              }
            }
          },
          shapes = ListItemDefaults.segmentedShapes(index = 0, count = 2),
        )
      }

      item {
        ListItem(
          leadingContent = { Icon(Icons.Rounded.LockClock, contentDescription = null) },
          supportingContent = {
            FlowRow(
              horizontalArrangement = Arrangement.spacedBy(8.dp),
              modifier = Modifier.padding(top = 4.dp),
            ) {
              LockDelay.entries.forEach { delay ->
                FilterChip(
                  selected = settings.lockDelay == delay,
                  onClick = { actions.setLockDelay(delay) },
                  enabled = settings.appLock && lockAvailable,
                  label = { Text(stringResource(delay.label)) },
                )
              }
            }
          },
          shapes = ListItemDefaults.segmentedShapes(index = 1, count = 2),
          colors = settingsColors(),
        ) {
          Text(stringResource(R.string.settings_lock_delay))
        }
      }

      section(R.string.settings_about)

      item {
        ListItem(
          leadingContent = { Icon(Icons.Rounded.Info, contentDescription = null) },
          supportingContent = { Text(version) },
          shapes = ListItemDefaults.segmentedShapes(index = 0, count = 2),
          colors = settingsColors(),
        ) {
          Text(stringResource(R.string.settings_version))
        }
      }

      item {
        ListItem(
          onClick = { showLicenses = true },
          leadingContent = { Icon(Icons.Rounded.Gavel, contentDescription = null) },
          shapes = ListItemDefaults.segmentedShapes(index = 1, count = 2),
          colors = settingsColors(),
        ) {
          Text(stringResource(R.string.settings_licenses))
        }
      }
    }
  }

  if (showLicenses) {
    LicensesDialog(onDismiss = { showLicenses = false })
  }
}

private fun LazyListScope.section(@StringRes title: Int, first: Boolean = false) {
  item {
    Text(
      text = stringResource(title),
      style = MaterialTheme.typography.titleSmall,
      color = MaterialTheme.colorScheme.primary,
      modifier = Modifier.padding(start = 4.dp, top = if (first) 8.dp else 24.dp, bottom = 8.dp),
    )
  }
}

@Composable
private fun SwitchItem(
  icon: ImageVector,
  @StringRes title: Int,
  @StringRes body: Int,
  checked: Boolean,
  onCheckedChange: (Boolean) -> Unit,
  shapes: ListItemShapes,
  enabled: Boolean = true,
) {
  ListItem(
    checked = checked,
    onCheckedChange = onCheckedChange,
    enabled = enabled,
    leadingContent = { Icon(icon, contentDescription = null) },
    supportingContent = { Text(stringResource(body)) },
    trailingContent = { Switch(checked = checked, onCheckedChange = null, enabled = enabled) },
    shapes = shapes,
    colors = settingsColors(),
  ) {
    Text(stringResource(title))
  }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun <T> ConnectedChoice(
  options: List<T>,
  selected: T,
  label: @Composable (T) -> String,
  onSelect: (T) -> Unit,
) {
  Row(
    horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween),
    modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
  ) {
    options.forEachIndexed { index, option ->
      ToggleButton(
        checked = option == selected,
        onCheckedChange = { onSelect(option) },
        shapes = when (index) {
          0 -> ButtonGroupDefaults.connectedLeadingButtonShapes()
          options.lastIndex -> ButtonGroupDefaults.connectedTrailingButtonShapes()
          else -> ButtonGroupDefaults.connectedMiddleButtonShapes()
        },
        modifier = Modifier.weight(1f),
      ) {
        Text(label(option), maxLines = 1)
      }
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CompactSlider(
  value: Int,
  range: IntRange,
  onValueChange: (Int) -> Unit,
) {
  val interactionSource = remember { MutableInteractionSource() }

  val state = remember(range) {
    SliderState(
      value = value.toFloat(),
      steps = range.last - range.first - 1,
      trackRange = range.first.toFloat()..range.last.toFloat(),
    )
  }

  state.value = value.toFloat()

  Slider(
    state = state,
    onValueChange = { position ->
      val step = position.roundToInt()

      if (step != value) {
        onValueChange(step)
      }
    },
    interactionSource = interactionSource,
    thumb = {
      SliderDefaults.Thumb(
        interactionSource = interactionSource,
        thumbSize = DpSize(4.dp, 24.dp),
      )
    },
    track = { sliderState ->
      SliderDefaults.Track(
        sliderState = sliderState,
        thumbTrackGapSize = 4.dp,
        modifier = Modifier.height(8.dp),
      )
    },
  )
}

@Composable
private fun LicensesDialog(onDismiss: () -> Unit) {
  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text(stringResource(R.string.settings_licenses)) },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
          text = stringResource(R.string.settings_licenses_body),
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        LICENSES.forEach { name ->
          Column {
            Text(name, style = MaterialTheme.typography.bodyLarge)
            Text(
              text = stringResource(R.string.settings_license_apache),
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
      }
    },
    confirmButton = {
      TextButton(onClick = onDismiss) {
        Text(stringResource(R.string.action_close))
      }
    },
  )
}

@Composable
private fun settingsColors(): ListItemColors = ListItemDefaults.segmentedColors(
  containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
  selectedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
  disabledContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
  selectedContentColor = MaterialTheme.colorScheme.onSurface,
  selectedLeadingContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
  selectedSupportingContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
  selectedTrailingContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
)

private val ThemeMode.label: Int
  @StringRes get() = when (this) {
    ThemeMode.System -> R.string.settings_theme_system
    ThemeMode.Light -> R.string.settings_theme_light
    ThemeMode.Dark -> R.string.settings_theme_dark
  }

private val TapAction.label: Int
  @StringRes get() = when (this) {
    TapAction.Details -> R.string.settings_tap_action_details
    TapAction.View -> R.string.settings_tap_action_view
    TapAction.OpenWith -> R.string.settings_tap_action_open_with
  }

private val ThumbnailMode.label: Int
  @StringRes get() = when (this) {
    ThumbnailMode.Always -> R.string.settings_thumbnails_always
    ThumbnailMode.WifiOnly -> R.string.settings_wifi_only
    ThumbnailMode.Never -> R.string.settings_thumbnails_never
  }

private val LockDelay.label: Int
  @StringRes get() = when (this) {
    LockDelay.Immediately -> R.string.settings_lock_delay_immediately
    LockDelay.Minute -> R.string.settings_lock_delay_minute
    LockDelay.FiveMinutes -> R.string.settings_lock_delay_five_minutes
  }

private object PreviewSettingsActions : SettingsActions {
  override fun setTheme(theme: ThemeMode) = Unit
  override fun setDynamicColor(enabled: Boolean) = Unit
  override fun setPureBlack(enabled: Boolean) = Unit
  override fun setWifiOnly(enabled: Boolean) = Unit
  override fun setParallelTransfers(count: Int) = Unit
  override fun setDefaultExpiry(preset: ExpiryPreset) = Unit
  override fun setShowHidden(enabled: Boolean) = Unit
  override fun setTapAction(action: TapAction) = Unit
  override fun setThumbnails(mode: ThumbnailMode) = Unit
  override fun setThumbnailMaxSize(megabytes: Int) = Unit
  override fun clearImageCache() = Unit
  override fun setAppLock(enabled: Boolean) = Unit
  override fun setLockDelay(delay: LockDelay) = Unit
}

@Preview(showBackground = true, heightDp = 2200)
@Composable
private fun SettingsPreview() {
  S3DelverTheme(dynamicColor = false) {
    SettingsContent(settings = Settings(), cacheSize = 12_000_000, lockAvailable = true, actions = PreviewSettingsActions, onBack = {})
  }
}
