package domain

sealed interface ActionResult<out T>

data class SuccessResult<out T>(
  val successResult: T
) : ActionResult<T>

data class ErrorResult(
  val errorMessages: List<String>,
  val type: ErrorType
) : ActionResult<Nothing>

enum class ErrorType {
  VALIDATION,
  UNAUTHORIZED,
  FORBIDDEN,
  NOT_FOUND,
  CONFLICT,
  INTERNAL,
  UNAVAILABLE
}
