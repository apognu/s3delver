package com.github.apognu.s3delver.feature.lock

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes

class LockTimerTest {
  private var now = 0L
  private val timer = LockTimer { now }

  @Test
  fun `is locked until authenticated`() {
    timer.started(1.minutes)
    assertFalse(timer.unlocked)

    timer.unlock()
    assertTrue(timer.unlocked)
  }

  @Test
  fun `locks once away for the whole delay`() {
    open()

    leaveFor(59_999)
    timer.started(1.minutes)
    assertTrue(timer.unlocked)

    leaveFor(60_000)
    timer.started(1.minutes)
    assertFalse(timer.unlocked)
  }

  @Test
  fun `locks right away without a delay`() {
    open()

    leaveFor(0)
    timer.started(Duration.ZERO)
    assertFalse(timer.unlocked)
  }

  @Test
  fun `stays unlocked across activities and rotations`() {
    open()

    timer.started(Duration.ZERO)
    timer.stopped(changingConfigurations = false)
    now += 60_000
    timer.stopped(changingConfigurations = true)
    timer.started(Duration.ZERO)
    assertTrue(timer.unlocked)
  }

  @Test
  fun `authenticating while in the background counts as coming back`() {
    open()

    leaveFor(0)
    timer.unlock()
    timer.started(Duration.ZERO)
    assertTrue(timer.unlocked)
  }

  private fun open() {
    timer.started(1.minutes)
    timer.unlock()
  }

  private fun leaveFor(milliseconds: Long) {
    timer.stopped(changingConfigurations = false)
    now += milliseconds
  }
}
