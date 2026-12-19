package com.github.apognu.s3delver.data.crypto

import java.util.Base64
import javax.crypto.AEADBadTagException
import javax.crypto.KeyGenerator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

class SecretCipherTest {
  private val key = KeyGenerator.getInstance("AES").apply { init(256) }.generateKey()
  private val cipher = SecretCipher { key }

  @Test
  fun `round-trips secrets`() {
    val secret = "wJalrXUtnFEMI/K7MDENG/bPxRfiCYEXAMPLEKEY"

    assertEquals(secret, cipher.decrypt(cipher.encrypt(secret)))
  }

  @Test
  fun `uses a fresh IV for every encryption`() {
    assertNotEquals(cipher.encrypt("secret"), cipher.encrypt("secret"))
  }

  @Test(expected = AEADBadTagException::class)
  fun `rejects tampered payloads`() {
    val payload = Base64.getDecoder().decode(cipher.encrypt("secret"))
    payload[payload.lastIndex] = (payload.last() + 1).toByte()

    cipher.decrypt(Base64.getEncoder().encodeToString(payload))
  }
}
