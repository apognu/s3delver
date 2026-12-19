package com.github.apognu.s3delver.data.crypto

import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

class SecretCipher(private val key: () -> SecretKey) {
  fun encrypt(plaintext: String): String {
    val cipher = Cipher.getInstance(TRANSFORMATION).apply {
      init(Cipher.ENCRYPT_MODE, key())
    }

    val ciphertext = cipher.doFinal(plaintext.toByteArray(Charsets.UTF_8))

    return Base64.getEncoder().encodeToString(cipher.iv + ciphertext)
  }

  fun decrypt(encoded: String): String {
    val payload = Base64.getDecoder().decode(encoded)
    val iv = payload.copyOfRange(0, IV_SIZE)
    val ciphertext = payload.copyOfRange(IV_SIZE, payload.size)

    val cipher = Cipher.getInstance(TRANSFORMATION).apply {
      init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(TAG_SIZE_BITS, iv))
    }

    return cipher.doFinal(ciphertext).toString(Charsets.UTF_8)
  }

  private companion object {
    const val TRANSFORMATION = "AES/GCM/NoPadding"
    const val IV_SIZE = 12
    const val TAG_SIZE_BITS = 128
  }
}
