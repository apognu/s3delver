package com.github.apognu.s3delver.data.s3

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes

class PresignTest {
  @Test
  fun `custom expiry accepts positive amounts within a week`() {
    assertEquals(90.minutes, customExpiry("90", ExpiryUnit.Minutes))
    assertEquals(36.hours, customExpiry(" 36 ", ExpiryUnit.Hours))
    assertEquals(7.days, customExpiry("7", ExpiryUnit.Days))
  }

  @Test
  fun `custom expiry rejects invalid amounts`() {
    assertNull(customExpiry("", ExpiryUnit.Hours))
    assertNull(customExpiry("0", ExpiryUnit.Hours))
    assertNull(customExpiry("-1", ExpiryUnit.Hours))
    assertNull(customExpiry("1.5", ExpiryUnit.Hours))
    assertNull(customExpiry("8", ExpiryUnit.Days))
    assertNull(customExpiry("169", ExpiryUnit.Hours))
  }

  @Test
  fun `expiry parts use the largest exact unit`() {
    assertEquals(15 to ExpiryUnit.Minutes, 15.minutes.toExpiryParts())
    assertEquals(90 to ExpiryUnit.Minutes, 90.minutes.toExpiryParts())
    assertEquals(36 to ExpiryUnit.Hours, 36.hours.toExpiryParts())
    assertEquals(7 to ExpiryUnit.Days, 7.days.toExpiryParts())
  }
}
