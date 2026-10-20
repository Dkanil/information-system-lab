package controller

import com.fasterxml.jackson.databind.JsonMappingException
import jakarta.persistence.EntityNotFoundException
import org.springframework.dao.DataIntegrityViolationException
import org.springframework.core.NestedRuntimeException
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.http.converter.HttpMessageNotReadableException
import org.springframework.orm.jpa.JpaSystemException
import org.springframework.transaction.TransactionSystemException
import org.springframework.web.bind.MissingServletRequestParameterException
import org.springframework.web.bind.annotation.ExceptionHandler
import org.springframework.web.bind.annotation.RestControllerAdvice
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException
import org.springframework.web.server.ResponseStatusException
import java.sql.SQLException

data class ApiError(val message: String, val errors: Map<String, String> = emptyMap())

@RestControllerAdvice
class ApiExceptionHandler {
  @ExceptionHandler(ResponseStatusException::class)
  fun actionError(error: ResponseStatusException) = ResponseEntity.status(error.statusCode)
    .body(ApiError(error.reason ?: "Invalid input"))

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

  @ExceptionHandler(TransactionSystemException::class, JpaSystemException::class)
  fun persistenceFailure(error: NestedRuntimeException): ResponseEntity<ApiError> {
    val cause = error.mostSpecificCause
    if (cause is SQLException && cause.sqlState?.startsWith("23") == true) return conflict()
    throw error
  }

  @ExceptionHandler(IllegalArgumentException::class)
  fun invalid(error: IllegalArgumentException) = ResponseEntity.badRequest().body(ApiError(error.message ?: "Invalid input"))
}
