package controller

import domain.ActionResult
import domain.ErrorResult
import domain.SuccessResult
import org.springframework.http.HttpStatus
import org.springframework.web.server.ResponseStatusException

internal fun <T> ActionResult<T>.getOrThrow(): T = when (this) {
  is SuccessResult -> successResult
  is ErrorResult -> throw ResponseStatusException(HttpStatus.BAD_REQUEST, errorMessages.joinToString("; "))
}
