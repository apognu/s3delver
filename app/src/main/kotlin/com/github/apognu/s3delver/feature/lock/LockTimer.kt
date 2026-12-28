package com.github.apognu.s3delver.feature.lock

import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds

class LockTimer(private val now: () -> Long) {
  private var visible = 0
  private var leftAt: Long? = null

  var unlocked = false
    private set

  fun started(delay: Duration) {
    val left = leftAt

    if (left != null && (now() - left).milliseconds >= delay) {
      unlocked = false
    }

    leftAt = null
    visible++
  }

  fun stopped(changingConfigurations: Boolean) {
    visible--

    if (visible == 0 && !changingConfigurations) {
      leftAt = now()
    }
  }

  fun unlock() {
    unlocked = true
    leftAt = null
  }
}
