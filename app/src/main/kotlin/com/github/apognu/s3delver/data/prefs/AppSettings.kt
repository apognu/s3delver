package com.github.apognu.s3delver.data.prefs

import android.app.UiModeManager
import android.content.Context
import androidx.core.content.edit
import androidx.core.content.getSystemService
import com.github.apognu.s3delver.data.s3.ExpiryPreset
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes

enum class ThemeMode(val nightMode: Int) {
  System(UiModeManager.MODE_NIGHT_AUTO),
  Light(UiModeManager.MODE_NIGHT_NO),
  Dark(UiModeManager.MODE_NIGHT_YES),
}

enum class ThumbnailMode { Always, WifiOnly, Never }

val THUMBNAIL_MAX_SIZES = listOf(5, 10, 25, 50)

private const val DEFAULT_THUMBNAIL_MAX_SIZE = 10

enum class TapAction { Details, View, OpenWith }

enum class LockDelay(val duration: Duration) {
  Immediately(Duration.ZERO),
  Minute(1.minutes),
  FiveMinutes(5.minutes),
}

const val MIN_PARALLEL_TRANSFERS = 1
const val MAX_PARALLEL_TRANSFERS = 4

data class Settings(
  val theme: ThemeMode = ThemeMode.System,
  val dynamicColor: Boolean = true,
  val pureBlack: Boolean = false,
  val wifiOnly: Boolean = false,
  val parallelTransfers: Int = 2,
  val defaultExpiry: ExpiryPreset = ExpiryPreset.Hour,
  val showHidden: Boolean = false,
  val tapAction: TapAction = TapAction.Details,
  val thumbnails: ThumbnailMode = ThumbnailMode.WifiOnly,
  val thumbnailMaxSize: Int = DEFAULT_THUMBNAIL_MAX_SIZE,
  val appLock: Boolean = false,
  val lockDelay: LockDelay = LockDelay.Minute,
)

@Singleton
class AppSettings @Inject constructor(
  @ApplicationContext private val context: Context,
) {
  private val prefs = context.getSharedPreferences("settings", Context.MODE_PRIVATE)

  private val _settings = MutableStateFlow(
    Settings(
      theme = enumOf(prefs.getString(KEY_THEME, null), ThemeMode.System),
      dynamicColor = prefs.getBoolean(KEY_DYNAMIC_COLOR, true),
      pureBlack = prefs.getBoolean(KEY_PURE_BLACK, false),
      wifiOnly = prefs.getBoolean(KEY_WIFI_ONLY, false),
      parallelTransfers = prefs.getInt(KEY_PARALLEL_TRANSFERS, 2).coerceIn(MIN_PARALLEL_TRANSFERS, MAX_PARALLEL_TRANSFERS),
      defaultExpiry = enumOf(prefs.getString(KEY_DEFAULT_EXPIRY, null), ExpiryPreset.Hour),
      showHidden = prefs.getBoolean(KEY_SHOW_HIDDEN, false),
      tapAction = enumOf(prefs.getString(KEY_TAP_ACTION, null), TapAction.Details),
      thumbnails = enumOf(prefs.getString(KEY_THUMBNAILS, null), ThumbnailMode.WifiOnly),
      thumbnailMaxSize = prefs.getInt(KEY_THUMBNAIL_MAX_SIZE, DEFAULT_THUMBNAIL_MAX_SIZE),
      appLock = prefs.getBoolean(KEY_APP_LOCK, false),
      lockDelay = enumOf(prefs.getString(KEY_LOCK_DELAY, null), LockDelay.Minute),
    ),
  )

  val settings: StateFlow<Settings> = _settings.asStateFlow()

  // The system persists the night mode per application and applies it before any activity is drawn, splash screen included.
  fun setTheme(theme: ThemeMode) {
    update { it.copy(theme = theme) }
    prefs.edit { putString(KEY_THEME, theme.name) }

    context.getSystemService<UiModeManager>()?.setApplicationNightMode(theme.nightMode)
  }

  fun setDynamicColor(enabled: Boolean) {
    update { it.copy(dynamicColor = enabled) }
    prefs.edit { putBoolean(KEY_DYNAMIC_COLOR, enabled) }
  }

  fun setPureBlack(enabled: Boolean) {
    update { it.copy(pureBlack = enabled) }
    prefs.edit { putBoolean(KEY_PURE_BLACK, enabled) }
  }

  fun setWifiOnly(enabled: Boolean) {
    update { it.copy(wifiOnly = enabled) }
    prefs.edit { putBoolean(KEY_WIFI_ONLY, enabled) }
  }

  fun setParallelTransfers(count: Int) {
    val count = count.coerceIn(MIN_PARALLEL_TRANSFERS, MAX_PARALLEL_TRANSFERS)

    update { it.copy(parallelTransfers = count) }
    prefs.edit { putInt(KEY_PARALLEL_TRANSFERS, count) }
  }

  fun setDefaultExpiry(preset: ExpiryPreset) {
    update { it.copy(defaultExpiry = preset) }
    prefs.edit { putString(KEY_DEFAULT_EXPIRY, preset.name) }
  }

  fun setShowHidden(enabled: Boolean) {
    update { it.copy(showHidden = enabled) }
    prefs.edit { putBoolean(KEY_SHOW_HIDDEN, enabled) }
  }

  fun setTapAction(action: TapAction) {
    update { it.copy(tapAction = action) }
    prefs.edit { putString(KEY_TAP_ACTION, action.name) }
  }

  fun setThumbnails(mode: ThumbnailMode) {
    update { it.copy(thumbnails = mode) }
    prefs.edit { putString(KEY_THUMBNAILS, mode.name) }
  }

  fun setThumbnailMaxSize(megabytes: Int) {
    update { it.copy(thumbnailMaxSize = megabytes) }
    prefs.edit { putInt(KEY_THUMBNAIL_MAX_SIZE, megabytes) }
  }

  fun setAppLock(enabled: Boolean) {
    update { it.copy(appLock = enabled) }
    prefs.edit { putBoolean(KEY_APP_LOCK, enabled) }
  }

  fun setLockDelay(delay: LockDelay) {
    update { it.copy(lockDelay = delay) }
    prefs.edit { putString(KEY_LOCK_DELAY, delay.name) }
  }

  private fun update(transform: (Settings) -> Settings) = _settings.update(transform)

  private inline fun <reified T : Enum<T>> enumOf(name: String?, default: T): T =
    enumValues<T>().find { it.name == name } ?: default

  private companion object {
    const val KEY_THEME = "theme"
    const val KEY_DYNAMIC_COLOR = "dynamic_color"
    const val KEY_PURE_BLACK = "pure_black"
    const val KEY_WIFI_ONLY = "wifi_only"
    const val KEY_PARALLEL_TRANSFERS = "parallel_transfers"
    const val KEY_DEFAULT_EXPIRY = "default_expiry"
    const val KEY_SHOW_HIDDEN = "show_hidden"
    const val KEY_TAP_ACTION = "tap_action"
    const val KEY_THUMBNAILS = "thumbnails"
    const val KEY_THUMBNAIL_MAX_SIZE = "thumbnail_max_size"
    const val KEY_APP_LOCK = "app_lock"
    const val KEY_LOCK_DELAY = "lock_delay"
  }
}
