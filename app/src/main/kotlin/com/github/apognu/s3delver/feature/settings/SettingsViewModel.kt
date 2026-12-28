package com.github.apognu.s3delver.feature.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.github.apognu.s3delver.data.images.ImageCaches
import com.github.apognu.s3delver.data.prefs.AppSettings
import com.github.apognu.s3delver.data.prefs.LockDelay
import com.github.apognu.s3delver.data.prefs.Settings
import com.github.apognu.s3delver.data.prefs.TapAction
import com.github.apognu.s3delver.data.prefs.ThemeMode
import com.github.apognu.s3delver.data.prefs.ThumbnailMode
import com.github.apognu.s3delver.data.s3.ExpiryPreset
import com.github.apognu.s3delver.feature.lock.AppLock
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

interface SettingsActions {
  fun setTheme(theme: ThemeMode)
  fun setDynamicColor(enabled: Boolean)
  fun setPureBlack(enabled: Boolean)
  fun setWifiOnly(enabled: Boolean)
  fun setParallelTransfers(count: Int)
  fun setDefaultExpiry(preset: ExpiryPreset)
  fun setShowHidden(enabled: Boolean)
  fun setTapAction(action: TapAction)
  fun setThumbnails(mode: ThumbnailMode)
  fun setThumbnailMaxSize(megabytes: Int)
  fun clearImageCache()
  fun setAppLock(enabled: Boolean)
  fun setLockDelay(delay: LockDelay)
}

@HiltViewModel
class SettingsViewModel @Inject constructor(
  private val settings: AppSettings,
  private val images: ImageCaches,
  private val lock: AppLock,
) : ViewModel(), SettingsActions {
  val state: StateFlow<Settings> = settings.settings

  private val mutableCacheSize = MutableStateFlow<Long?>(null)

  val cacheSize: StateFlow<Long?> = mutableCacheSize.asStateFlow()

  val lockAvailable: Boolean
    get() = lock.available

  init {
    viewModelScope.launch { mutableCacheSize.value = images.size() }
  }

  override fun setTheme(theme: ThemeMode) = settings.setTheme(theme)

  override fun setDynamicColor(enabled: Boolean) = settings.setDynamicColor(enabled)

  override fun setPureBlack(enabled: Boolean) = settings.setPureBlack(enabled)

  override fun setWifiOnly(enabled: Boolean) = settings.setWifiOnly(enabled)

  override fun setParallelTransfers(count: Int) = settings.setParallelTransfers(count)

  override fun setDefaultExpiry(preset: ExpiryPreset) = settings.setDefaultExpiry(preset)

  override fun setShowHidden(enabled: Boolean) = settings.setShowHidden(enabled)

  override fun setTapAction(action: TapAction) = settings.setTapAction(action)

  override fun setThumbnails(mode: ThumbnailMode) = settings.setThumbnails(mode)

  override fun setThumbnailMaxSize(megabytes: Int) = settings.setThumbnailMaxSize(megabytes)

  override fun clearImageCache() {
    viewModelScope.launch {
      images.clear()
      mutableCacheSize.value = images.size()
    }
  }

  override fun setAppLock(enabled: Boolean) = lock.setEnabled(enabled)

  override fun setLockDelay(delay: LockDelay) = settings.setLockDelay(delay)
}
