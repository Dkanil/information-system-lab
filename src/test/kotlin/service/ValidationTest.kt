package service

import domain.ErrorResult
import domain.ErrorType
import kotlin.test.*

class ValidationTest {
  @Test fun `valid pagination accepts both page size boundaries`() {
    val pages = listOf(0 to 1, 0 to 100, Int.MAX_VALUE to 20)

    val results = pages.map { (offset, limit) -> validatePage(offset, limit) }

    results.forEach { assertNull(it) }
  }

  @Test fun `negative offset returns its validation message`() {
    val offset = -1

    val result = validatePage(offset, 20)

    assertEquals(ErrorResult(listOf("Offset must not be negative"), ErrorType.VALIDATION), result)
  }

  @Test fun `page sizes outside both boundaries are rejected`() {
    val limits = listOf(Int.MIN_VALUE, 0, 101, Int.MAX_VALUE)

    val results = limits.map { validatePage(0, it) }

    results.forEach {
      assertEquals(ErrorResult(listOf("Page size must be between 1 and 100"), ErrorType.VALIDATION), it)
    }
  }

  @Test fun `invalid offset and limit return both messages in order`() {
    val offset = -1
    val limit = 0

    val result = validatePage(offset, limit)

    assertEquals(ErrorResult(listOf("Offset must not be negative", "Page size must be between 1 and 100"), ErrorType.VALIDATION), result)
  }
}
