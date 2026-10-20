package controller

import domain.ErrorResult
import domain.ErrorType
import domain.SuccessResult
import org.springframework.web.server.ResponseStatusException
import kotlin.test.*

class ActionResultsMapperTest {
  @Test fun `success returns the original value`() {
    val value = Any()
    val success = SuccessResult(value)

    val result = success.getOrThrow()

    assertSame(value, result)
  }

  @Test fun `success preserves null`() {
    val success = SuccessResult<String?>(null)

    val result = success.getOrThrow()

    assertNull(result)
  }

  @Test fun `validation maps to HTTP 400`() {
    val failure = ErrorResult(listOf("First error", "Second error"), ErrorType.VALIDATION)

    val error = assertFailsWith<ResponseStatusException> { failure.getOrThrow() }

    assertEquals(400, error.statusCode.value())
    assertEquals("First error; Second error", error.reason)
  }

  @Test fun `unauthorized maps to HTTP 401`() {
    val failure = ErrorResult(listOf("First error", "Second error"), ErrorType.UNAUTHORIZED)

    val error = assertFailsWith<ResponseStatusException> { failure.getOrThrow() }

    assertEquals(401, error.statusCode.value())
    assertEquals("First error; Second error", error.reason)
  }

  @Test fun `forbidden maps to HTTP 403`() {
    val failure = ErrorResult(listOf("First error", "Second error"), ErrorType.FORBIDDEN)

    val error = assertFailsWith<ResponseStatusException> { failure.getOrThrow() }

    assertEquals(403, error.statusCode.value())
    assertEquals("First error; Second error", error.reason)
  }

  @Test fun `not_found maps to HTTP 404`() {
    val failure = ErrorResult(listOf("First error", "Second error"), ErrorType.NOT_FOUND)

    val error = assertFailsWith<ResponseStatusException> { failure.getOrThrow() }

    assertEquals(404, error.statusCode.value())
    assertEquals("First error; Second error", error.reason)
  }

  @Test fun `conflict maps to HTTP 409`() {
    val failure = ErrorResult(listOf("First error", "Second error"), ErrorType.CONFLICT)

    val error = assertFailsWith<ResponseStatusException> { failure.getOrThrow() }

    assertEquals(409, error.statusCode.value())
    assertEquals("First error; Second error", error.reason)
  }

  @Test fun `internal maps to HTTP 500`() {
    val failure = ErrorResult(listOf("First error", "Second error"), ErrorType.INTERNAL)

    val error = assertFailsWith<ResponseStatusException> { failure.getOrThrow() }

    assertEquals(500, error.statusCode.value())
    assertEquals("First error; Second error", error.reason)
  }

  @Test fun `unavailable maps to HTTP 503`() {
    val failure = ErrorResult(listOf("First error", "Second error"), ErrorType.UNAVAILABLE)

    val error = assertFailsWith<ResponseStatusException> { failure.getOrThrow() }

    assertEquals(503, error.statusCode.value())
    assertEquals("First error; Second error", error.reason)
  }
}
