package controller

import domain.ActionResult
import domain.ErrorType
import domain.ErrorResult
import domain.SuccessResult
import org.springframework.http.HttpStatus
import org.springframework.web.server.ResponseStatusException

internal fun <T> ActionResult<T>.getOrThrow(): T = when (this) {
  is SuccessResult -> successResult
  is ErrorResult -> {
    val status = when (type) {
      ErrorType.VALIDATION -> HttpStatus.BAD_REQUEST
      ErrorType.UNAUTHORIZED -> HttpStatus.UNAUTHORIZED
      ErrorType.FORBIDDEN -> HttpStatus.FORBIDDEN
      ErrorType.NOT_FOUND -> HttpStatus.NOT_FOUND
      ErrorType.CONFLICT -> HttpStatus.CONFLICT
      ErrorType.INTERNAL -> HttpStatus.INTERNAL_SERVER_ERROR
      ErrorType.UNAVAILABLE -> HttpStatus.SERVICE_UNAVAILABLE
    }
    throw ResponseStatusException(status, errorMessages.joinToString("; "))
  }
}
