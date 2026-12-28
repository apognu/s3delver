package com.github.apognu.s3delver.data

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import androidx.core.content.getSystemService
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.distinctUntilChanged
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class NetworkMonitor @Inject constructor(
  @ApplicationContext context: Context,
) {
  private val manager = context.getSystemService<ConnectivityManager>()!!

  val unmetered: Flow<Boolean> = callbackFlow {
    val callback = object : ConnectivityManager.NetworkCallback() {
      override fun onCapabilitiesChanged(network: Network, capabilities: NetworkCapabilities) {
        trySend(capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED))
      }

      override fun onLost(network: Network) {
        trySend(false)
      }
    }

    trySend(!manager.isActiveNetworkMetered)
    manager.registerDefaultNetworkCallback(callback)

    awaitClose { manager.unregisterNetworkCallback(callback) }
  }.conflate().distinctUntilChanged()
}
