package domain

data class ImportResult(
  val id: Long,
  val addedCount: Int,
  val skippedCount: Int = 0,
  val errors: List<ImportIssue> = emptyList()
)

data class ImportIssue(val record: Int, val message: String)
