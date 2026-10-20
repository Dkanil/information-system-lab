package controller

import com.fasterxml.jackson.databind.JsonMappingException
import jakarta.persistence.EntityNotFoundException
import jakarta.persistence.PersistenceException
import org.mockito.kotlin.*
import org.springframework.dao.ConcurrencyFailureException
import org.springframework.dao.DataAccessResourceFailureException
import org.springframework.http.HttpHeaders
import org.springframework.http.HttpInputMessage
import org.springframework.http.HttpMethod
import org.springframework.http.HttpStatus
import org.springframework.http.ProblemDetail
import org.springframework.http.converter.HttpMessageNotReadableException
import org.springframework.orm.jpa.JpaSystemException
import org.springframework.transaction.CannotCreateTransactionException
import org.springframework.transaction.TransactionSystemException
import org.springframework.web.ErrorResponseException
import org.springframework.web.HttpMediaTypeNotSupportedException
import org.springframework.web.HttpRequestMethodNotSupportedException
import org.springframework.web.bind.MissingServletRequestParameterException
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException
import org.springframework.web.server.ResponseStatusException
import java.sql.SQLException
import java.util.logging.Handler
import java.util.logging.Level
import java.util.logging.LogRecord
import java.util.logging.Logger
import kotlin.test.*

class ApiExceptionHandlerTest {
  private val handler = ApiExceptionHandler()

  @Test fun `action error preserves status and explicit message`() {
    val error = ResponseStatusException(HttpStatus.BAD_REQUEST, "First error; Second error")

    val response = handler.actionError(error)

    assertEquals(400, response.statusCode.value())
    assertEquals(ApiError("First error; Second error"), response.body)
  }

  @Test fun `action error without reason uses the problem title`() {
    val error = ResponseStatusException(HttpStatus.FORBIDDEN)
    error.body.title = "Access denied"

    val response = handler.actionError(error)

    assertEquals(403, response.statusCode.value())
    assertEquals("Access denied", response.body!!.message)
  }

  @Test fun `action error without reason or title uses a safe fallback`() {
    val problem = mock<ProblemDetail>()
    val error = mock<ResponseStatusException> {
      on { statusCode } doReturn HttpStatus.UNAUTHORIZED
      on { body } doReturn problem
    }

    val response = handler.actionError(error)

    assertEquals(401, response.statusCode.value())
    assertEquals("Request failed", response.body!!.message)
  }

  @Test fun `not found preserves the original object message`() {
    val error = EntityNotFoundException("Route with id=7 not found")

    val response = handler.notFound(error)

    assertEquals(404, response.statusCode.value())
    assertEquals("Route with id=7 not found", response.body!!.message)
  }

  @Test fun `not found without a message uses a fallback`() {
    val error = EntityNotFoundException()

    val response = handler.notFound(error)

    assertEquals(404, response.statusCode.value())
    assertEquals("Object not found", response.body!!.message)
  }

  @Test fun `unreadable JSON reports the complete nested field path`() {
    val parent = mock<JsonMappingException.Reference> { on { fieldName } doReturn "route" }
    val index = mock<JsonMappingException.Reference> { on { fieldName } doReturn null }
    val child = mock<JsonMappingException.Reference> { on { fieldName } doReturn "rating" }
    val mapping = mock<JsonMappingException> { on { path } doReturn listOf(parent, index, child) }
    val error = HttpMessageNotReadableException("Invalid JSON", IllegalArgumentException(mapping), mock<HttpInputMessage>())

    val response = handler.unreadable(error)

    assertEquals(400, response.statusCode.value())
    assertEquals(setOf("route.rating"), response.body!!.errors.keys)
    assertEquals(response.body!!.message, response.body!!.errors["route.rating"])
  }

  @Test fun `unreadable JSON without a mapping exception has no invented field`() {
    val error = HttpMessageNotReadableException("Invalid JSON", mock<HttpInputMessage>())

    val response = handler.unreadable(error)

    assertEquals(400, response.statusCode.value())
    assertEquals("A required value is missing or has an invalid type or numeric range", response.body!!.message)
    assertTrue(response.body!!.errors.isEmpty())
  }

  @Test fun `unreadable JSON with an empty field path has no invented field`() {
    val mapping = mock<JsonMappingException> { on { path } doReturn emptyList() }
    val error = HttpMessageNotReadableException("Invalid JSON", mapping, mock<HttpInputMessage>())

    val response = handler.unreadable(error)

    assertEquals(400, response.statusCode.value())
    assertTrue(response.body!!.errors.isEmpty())
  }

  @Test fun `invalid parameter identifies its name`() {
    val error = mock<MethodArgumentTypeMismatchException> { on { name } doReturn "sort" }

    val response = handler.wrongParameter(error)

    assertEquals(400, response.statusCode.value())
    assertEquals(ApiError("Invalid parameter", mapOf("sort" to "Invalid value for sort")), response.body)
  }

  @Test fun `missing parameter identifies its name`() {
    val error = mock<MissingServletRequestParameterException> { on { parameterName } doReturn "fromId" }

    val response = handler.missingParameter(error)

    assertEquals(400, response.statusCode.value())
    assertEquals(ApiError("Missing parameter", mapOf("fromId" to "This parameter is required")), response.body)
  }

  @Test fun `constraint conflict has a safe message`() {
    val expected = ApiError("The data conflicts with database constraints. Refresh the data and check related objects.")

    val response = handler.conflict()

    assertEquals(409, response.statusCode.value())
    assertEquals(expected, response.body)
  }

  @Test fun `constraint violation nested inside transaction commit returns 409`() {
    val error = TransactionSystemException("Commit failed", PersistenceException(SQLException("private SQL", "23514")))

    val response = handler.unexpected(error)

    assertEquals(409, response.statusCode.value())
    assertFalse(response.body!!.message.contains("private"))
  }

  @Test fun `constraint violation nested inside JPA returns 409`() {
    val error = JpaSystemException(PersistenceException(SQLException("private SQL", "23503")))

    val response = handler.unexpected(error)

    assertEquals(409, response.statusCode.value())
  }

  @Test fun `SQL connection failure returns 503 without exposing connection details`() {
    val error = TransactionSystemException("Connection failed", SQLException("private database address", "08006"))

    val response = handler.unexpected(error)

    assertEquals(503, response.statusCode.value())
    assertEquals(ApiError("Service temporarily unavailable"), response.body)
  }

  @Test fun `database shutdown recovery and connection exhaustion return 503`() {
    val errors = listOf("57P01", "57P02", "57P03", "53300").map { PersistenceException(SQLException("private details", it)) }

    val responses = errors.map { handler.unexpected(it) }

    responses.forEach {
      assertEquals(503, it.statusCode.value())
      assertEquals("Service temporarily unavailable", it.body!!.message)
    }
  }

  @Test fun `transaction connection acquisition failure returns 503`() {
    val error = CannotCreateTransactionException("private connection details")

    val response = handler.unexpected(error)

    assertEquals(503, response.statusCode.value())
    assertEquals("Service temporarily unavailable", response.body!!.message)
  }

  @Test fun `database resource failure returns 503`() {
    val error = DataAccessResourceFailureException("private connection details")

    val response = handler.unexpected(error)

    assertEquals(503, response.statusCode.value())
    assertEquals("Service temporarily unavailable", response.body!!.message)
  }

  @Test fun `SQL serialization and deadlock failures return 409`() {
    val errors = listOf("40001", "40P01").map { PersistenceException(SQLException("private details", it)) }

    val responses = errors.map { handler.unexpected(it) }

    responses.forEach {
      assertEquals(409, it.statusCode.value())
      assertEquals("The data was changed concurrently. Refresh the data and retry the operation.", it.body!!.message)
    }
  }

  @Test fun `translated concurrent modification returns 409`() {
    val error = ConcurrencyFailureException("private details")

    val response = handler.unexpected(error)

    assertEquals(409, response.statusCode.value())
    assertTrue(response.body!!.message.contains("concurrently"))
  }

  @Test fun `unclassified SQL errors including missing SQLSTATE return 500`() {
    val errors = listOf(SQLException("private SQL"), SQLException("private SQL", "XX000"), SQLException("private SQL", "42P01"))

    val responses = errors.map { handler.unexpected(PersistenceException(it)) }

    responses.forEach {
      assertEquals(500, it.statusCode.value())
      assertEquals(ApiError("Internal server error"), it.body)
    }
  }

  @Test fun `unexpected programming errors return safe 500 instead of 400`() {
    val errors = listOf(IllegalArgumentException("private argument"), IllegalStateException("private state"))

    val responses = errors.map { handler.unexpected(it) }

    responses.forEach {
      assertEquals(500, it.statusCode.value())
      assertEquals(ApiError("Internal server error"), it.body)
    }
  }

  @Test fun `explicit server errors preserve status and hide reasons`() {
    val errors = listOf(HttpStatus.INTERNAL_SERVER_ERROR, HttpStatus.SERVICE_UNAVAILABLE)
      .map { ResponseStatusException(it, "private failure") }

    val responses = errors.map { handler.actionError(it) }

    assertEquals(listOf(500, 503), responses.map { it.statusCode.value() })
    assertEquals(listOf("Internal server error", "Service temporarily unavailable"), responses.map { it.body!!.message })
  }

  @Test fun `unsupported HTTP method preserves 405 and allowed methods`() {
    val error = HttpRequestMethodNotSupportedException("POST", listOf("GET"))

    val response = handler.unexpected(error)

    assertEquals(405, response.statusCode.value())
    assertEquals(setOf(HttpMethod.GET), response.headers.allow)
  }

  @Test fun `unsupported content type preserves 415`() {
    val error = HttpMediaTypeNotSupportedException("Unsupported content type")

    val response = handler.unexpected(error)

    assertEquals(415, response.statusCode.value())
  }

  @Test fun `framework error without detail uses its title and preserves headers`() {
    val problem = mock<ProblemDetail> { on { title } doReturn "Access denied" }
    val headers = HttpHeaders().apply { set("WWW-Authenticate", "Bearer") }
    val error = mock<ErrorResponseException> {
      on { statusCode } doReturn HttpStatus.UNAUTHORIZED
      on { body } doReturn problem
      on { getHeaders() } doReturn headers
    }

    val response = handler.unexpected(error)

    assertEquals(401, response.statusCode.value())
    assertEquals("Access denied", response.body!!.message)
    assertEquals("Bearer", response.headers.getFirst("WWW-Authenticate"))
  }

  @Test fun `framework error without detail or title uses a fallback`() {
    val problem = mock<ProblemDetail>()
    val error = mock<ErrorResponseException> {
      on { statusCode } doReturn HttpStatus.FORBIDDEN
      on { body } doReturn problem
    }

    val response = handler.unexpected(error)

    assertEquals(403, response.statusCode.value())
    assertEquals("Request failed", response.body!!.message)
  }

  @Test fun `framework server failure preserves its status and hides details`() {
    val error = ErrorResponseException(HttpStatus.BAD_GATEWAY)
    error.body.detail = "private server details"

    val response = handler.unexpected(error)

    assertEquals(502, response.statusCode.value())
    assertEquals("Internal server error", response.body!!.message)
  }

  @Test fun `server failure logs the original exception and HTTP status`() {
    val failure = IllegalStateException("Private failure details")
    val logger = Logger.getLogger(ApiExceptionHandler::class.java.name)
    val output = mock<Handler>()
    val record = argumentCaptor<LogRecord>()
    val previousLevel = logger.level
    val previousPropagation = logger.useParentHandlers
    logger.level = Level.ALL
    logger.useParentHandlers = false
    logger.addHandler(output)
    try {
      val response = handler.unexpected(failure)

      assertEquals(500, response.statusCode.value())
      assertEquals("Internal server error", response.body!!.message)
      verify(output).publish(record.capture())
      assertSame(failure, record.firstValue.thrown)
      assertEquals(Level.SEVERE, record.firstValue.level)
      assertEquals("Request failed with HTTP 500", record.firstValue.message)
    } finally {
      logger.removeHandler(output)
      logger.level = previousLevel
      logger.useParentHandlers = previousPropagation
    }
  }
}
