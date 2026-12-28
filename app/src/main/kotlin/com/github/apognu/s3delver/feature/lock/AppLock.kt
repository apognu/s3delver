package com.github.apognu.s3delver.feature.lock

import android.app.Activity
import android.app.Application
import android.app.KeyguardManager
import android.content.Context
import android.os.Bundle
import android.os.SystemClock
import androidx.core.content.getSystemService
import com.github.apognu.s3delver.data.prefs.AppSettings
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AppLock @Inject constructor(
  @ApplicationContext context: Context,
  private val settings: AppSettings,
) : Application.ActivityLifecycleCallbacks {
  private val keyguard = context.getSystemService<KeyguardManager>()!!
  private val timer = LockTimer(SystemClock::elapsedRealtime)
  private val mutableLocked = MutableStateFlow(required())

  val locked: StateFlow<Boolean> = mutableLocked.asStateFlow()

  // Without a screen lock on the device, there is nothing to authenticate with and the application could never be opened again.
  val available: Boolean
    get() = keyguard.isDeviceSecure

  fun unlock() {
    timer.unlock()
    refresh()
  }

  // Only called once the user has authenticated, who should not be asked again right after enabling the lock.
  fun setEnabled(enabled: Boolean) {
    settings.setAppLock(enabled)
    unlock()
  }

  override fun onActivityStarted(activity: Activity) {
    timer.started(settings.settings.value.lockDelay.duration)
    refresh()
  }

  override fun onActivityStopped(activity: Activity) = timer.stopped(activity.isChangingConfigurations)

  override fun onActivityCreated(activity: Activity, savedInstanceState: Bundle?) = Unit
  override fun onActivityResumed(activity: Activity) = Unit
  override fun onActivityPaused(activity: Activity) = Unit
  override fun onActivitySaveInstanceState(activity: Activity, outState: Bundle) = Unit
  override fun onActivityDestroyed(activity: Activity) = Unit

  private fun refresh() {
    mutableLocked.value = required()
  }

  private fun required(): Boolean = settings.settings.value.appLock && !timer.unlocked && available
}
