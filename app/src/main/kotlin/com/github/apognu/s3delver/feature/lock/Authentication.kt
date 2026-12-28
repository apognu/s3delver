package com.github.apognu.s3delver.feature.lock

import android.content.Context
import android.hardware.biometrics.BiometricManager.Authenticators
import android.hardware.biometrics.BiometricPrompt
import android.os.CancellationSignal
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume

sealed interface Authentication {
  data object Success : Authentication
  data object Cancelled : Authentication
  data class Failed(val message: String) : Authentication
}

suspend fun Context.authenticate(title: String): Authentication = suspendCancellableCoroutine { continuation ->
  val signal = CancellationSignal()

  val callback = object : BiometricPrompt.AuthenticationCallback() {
    override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) = finish(Authentication.Success)

    override fun onAuthenticationError(code: Int, message: CharSequence) = finish(
      when (code) {
        BiometricPrompt.BIOMETRIC_ERROR_CANCELED, BiometricPrompt.BIOMETRIC_ERROR_USER_CANCELED -> Authentication.Cancelled
        else -> Authentication.Failed(message.toString())
      },
    )

    private fun finish(result: Authentication) {
      if (continuation.isActive) {
        continuation.resume(result)
      }
    }
  }

  continuation.invokeOnCancellation { signal.cancel() }

  BiometricPrompt.Builder(this)
    .setTitle(title)
    .setAllowedAuthenticators(Authenticators.BIOMETRIC_WEAK or Authenticators.DEVICE_CREDENTIAL)
    .setConfirmationRequired(false)
    .build()
    .authenticate(signal, mainExecutor, callback)
}
