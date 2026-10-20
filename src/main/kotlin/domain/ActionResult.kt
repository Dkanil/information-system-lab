package domain

sealed interface ActionResult<out T>

data class SuccessResult<out T>(
  val successResult: T
) : ActionResult<T>

data class ErrorResult(
  val errorMessages: List<String>
) : ActionResult<Nothing>
