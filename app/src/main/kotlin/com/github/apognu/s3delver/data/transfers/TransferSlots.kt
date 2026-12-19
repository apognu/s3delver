package com.github.apognu.s3delver.data.transfers

import com.github.apognu.s3delver.data.prefs.AppSettings
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update

// A semaphore cannot change its permit count, while the limit follows the setting for transfers that are still waiting.
@Singleton
class TransferSlots @Inject constructor(
  private val settings: AppSettings,
) {
  private val running = MutableStateFlow(0)

  suspend fun <T> withSlot(block: suspend () -> T): T {
    acquire()

    try {
      return block()
    } finally {
      running.update { it - 1 }
    }
  }

  private suspend fun acquire() {
    while (true) {
      val count = combine(running, settings.settings) { count, settings -> count to settings.parallelTransfers }
        .first { (count, limit) -> count < limit }
        .first

      if (running.compareAndSet(count, count + 1)) {
        return
      }
    }
  }
}
