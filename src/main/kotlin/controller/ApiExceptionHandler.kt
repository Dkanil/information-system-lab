package controller

import com.fasterxml.jackson.databind.JsonMappingException
import jakarta.persistence.EntityNotFoundException
import org.springframework.dao.DataIntegrityViolationException
import org.springframework.dao.DataAccessResourceFailureException
import org.springframework.dao.ConcurrencyFailureException
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.http.converter.HttpMessageNotReadableException
import org.springframework.transaction.CannotCreateTransactionException
import org.springframework.web.ErrorResponse
import org.springframework.web.bind.MissingServletRequestParameterException
import org.springframework.web.bind.annotation.ExceptionHandler
import org.springframework.web.bind.annotation.RestControllerAdvice
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException
import org.springframework.web.server.ResponseStatusException
import java.sql.SQLException
import java.util.logging.Level
import java.util.logging.Logger

data class ApiError(val message: String, val errors: Map<String, String> = emptyMap())

@RestControllerAdvice
class ApiExceptionHandler {
  private val logger = Logger.getLogger(ApiExceptionHandler::class.java.name)

  @ExceptionHandler(ResponseStatusException::class)
  fun actionError(error: ResponseStatusException): ResponseEntity<ApiError> {
    if (error.statusCode.is5xxServerError) return serverError(error.statusCode, error)
    return ResponseEntity.status(error.statusCode).headers(error.headers)
      .body(ApiError(error.reason ?: error.body.title ?: "Request failed"))
  }

  @ExceptionHandler(EntityNotFoundException::class)
  fun notFound(error: EntityNotFoundException) =
    ResponseEntity.status(HttpStatus.NOT_FOUND).body(ApiError(error.message ?: "Object not found"))

  @ExceptionHandler(HttpMessageNotReadableException::class)
  fun unreadable(error: HttpMessageNotReadableException): ResponseEntity<ApiError> {
    val mapping = generateSequence<Throwable>(error) { it.cause }.filterIsInstance<JsonMappingException>().firstOrNull()
    val field = mapping?.path?.mapNotNull { it.fieldName }?.joinToString(".")?.takeIf { it.isNotEmpty() }
    val message = "A required value is missing or has an invalid type or numeric range"
    return ResponseEntity.badRequest().body(ApiError(message, field?.let { mapOf(it to message) } ?: emptyMap()))
  }

  @ExceptionHandler(MethodArgumentTypeMismatchException::class)
  fun wrongParameter(error: MethodArgumentTypeMismatchException) = ResponseEntity.badRequest()
    .body(ApiError("Invalid parameter", mapOf(error.name to "Invalid value for ${error.name}")))

  @ExceptionHandler(MissingServletRequestParameterException::class)
  fun missingParameter(error: MissingServletRequestParameterException) = ResponseEntity.badRequest()
    .body(ApiError("Missing parameter", mapOf(error.parameterName to "This parameter is required")))

  @ExceptionHandler(DataIntegrityViolationException::class)
  fun conflict() = ResponseEntity.status(HttpStatus.CONFLICT)
    .body(ApiError("The data conflicts with database constraints. Refresh the data and check related objects."))

  @ExceptionHandler(Exception::class)
  fun unexpected(error: Exception): ResponseEntity<ApiError> {
    val causes = generateSequence<Throwable>(error) { it.cause }.toList()
    if (causes.any {
        it is DataAccessResourceFailureException || it is CannotCreateTransactionException ||
          (it is SQLException && (it.sqlState?.startsWith("08") == true || it.sqlState in listOf("57P01", "57P02", "57P03", "53300")))
      }) return serverError(HttpStatus.SERVICE_UNAVAILABLE, error)
    if (causes.any { it is SQLException && it.sqlState?.startsWith("23") == true }) return conflict()
    if (causes.any { it is ConcurrencyFailureException || (it is SQLException && it.sqlState?.startsWith("40") == true) }) {
      return ResponseEntity.status(HttpStatus.CONFLICT)
        .body(ApiError("The data was changed concurrently. Refresh the data and retry the operation."))
    }
    if (error is ErrorResponse) {
      if (error.statusCode.is5xxServerError) return serverError(error.statusCode, error)
      return ResponseEntity.status(error.statusCode).headers(error.headers)
        .body(ApiError(error.body.detail ?: error.body.title ?: "Request failed"))
    }
    return serverError(HttpStatus.INTERNAL_SERVER_ERROR, error)
  }

  private fun serverError(status: org.springframework.http.HttpStatusCode, error: Exception): ResponseEntity<ApiError> {
    logger.log(Level.SEVERE, "Request failed with HTTP ${status.value()}", error)
    val message = if (status == HttpStatus.SERVICE_UNAVAILABLE) "Service temporarily unavailable" else "Internal server error"
    return ResponseEntity.status(status).body(ApiError(message))
  }
}
