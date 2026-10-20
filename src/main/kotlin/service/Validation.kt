package service

import domain.ErrorType
import domain.ErrorResult

internal fun validatePage(offset: Int, limit: Int): ErrorResult? {
  val errors = mutableListOf<String>()
  if (offset < 0) errors.add("Offset must not be negative")
  if (limit !in 1..100) errors.add("Page size must be between 1 and 100")
  return if (errors.isEmpty()) null else ErrorResult(errors, ErrorType.VALIDATION)
}
