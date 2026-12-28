package com.github.apognu.s3delver.feature.conflicts

import com.github.apognu.s3delver.data.s3.ConflictChoice
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ConflictResolverTest {
  private val resolver = ConflictResolver()

  @Test
  fun `asks nothing without conflicts`() = runTest {
    assertEquals(emptyMap<String, ConflictChoice>(), resolver.ask(emptyList()))
  }

  @Test
  fun `applies the last choice to the remaining files`() = runTest {
    val choices = async { resolver.ask(listOf("a", "b", "c")) }

    runCurrent()
    assertEquals(ConflictPrompt("a", others = 2), resolver.prompt.value)
    resolver.choose(ConflictChoice.Skip, all = false)

    runCurrent()
    assertEquals(ConflictPrompt("b", others = 1), resolver.prompt.value)
    resolver.choose(ConflictChoice.Replace, all = true)

    assertEquals(
      mapOf("a" to ConflictChoice.Skip, "b" to ConflictChoice.Replace, "c" to ConflictChoice.Replace),
      choices.await(),
    )
    assertNull(resolver.prompt.value)
  }

  @Test
  fun `returns nothing when cancelled`() = runTest {
    val choices = async { resolver.ask(listOf("a", "b")) }

    runCurrent()
    resolver.cancel()

    assertNull(choices.await())
    assertNull(resolver.prompt.value)
  }
}
