package com.github.apognu.s3delver.feature.settings

import androidx.lifecycle.ViewModel
import com.github.apognu.s3delver.data.prefs.AppSettings
import com.github.apognu.s3delver.data.prefs.Settings
import com.github.apognu.s3delver.data.prefs.TapAction
import com.github.apognu.s3delver.data.prefs.ThemeMode
import com.github.apognu.s3delver.data.s3.ExpiryPreset
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.StateFlow

interface SettingsActions {
  fun setTheme(theme: ThemeMode)
  fun setDynamicColor(enabled: Boolean)
  fun setPureBlack(enabled: Boolean)
  fun setWifiOnly(enabled: Boolean)
  fun setParallelTransfers(count: Int)
  fun setDefaultExpiry(preset: ExpiryPreset)
  fun setShowHidden(enabled: Boolean)
  fun setTapAction(action: TapAction)
}

@HiltViewModel
class SettingsViewModel @Inject constructor(
  private val settings: AppSettings,
) : ViewModel(), SettingsActions {
  val state: StateFlow<Settings> = settings.settings

  override fun setTheme(theme: ThemeMode) = settings.setTheme(theme)

  override fun setDynamicColor(enabled: Boolean) = settings.setDynamicColor(enabled)

  override fun setPureBlack(enabled: Boolean) = settings.setPureBlack(enabled)

  override fun setWifiOnly(enabled: Boolean) = settings.setWifiOnly(enabled)

  override fun setParallelTransfers(count: Int) = settings.setParallelTransfers(count)

  override fun setDefaultExpiry(preset: ExpiryPreset) = settings.setDefaultExpiry(preset)

  override fun setShowHidden(enabled: Boolean) = settings.setShowHidden(enabled)

  override fun setTapAction(action: TapAction) = settings.setTapAction(action)
}
