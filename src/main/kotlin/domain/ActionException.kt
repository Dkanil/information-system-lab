package domain

class ActionException(val error: ErrorResult) : RuntimeException(error.errorMessages.joinToString("; "))

fun <T> ActionResult<T>.valueOrThrow(): T = when (this) {
  is SuccessResult -> successResult
  is ErrorResult -> throw ActionException(this)
}
