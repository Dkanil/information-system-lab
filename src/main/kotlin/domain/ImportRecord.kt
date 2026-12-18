package org.example.domain

data class ImportRecord(
  val id: Long,
  val status: ImportStatus,
  val username: String,
  val addedCount: Int?,
  val fileAvailable: Boolean,
  val fileState: ImportFileState
)

enum class ImportStatus {
  PENDING, SUCCESS, FAILED
}

enum class ImportFileState {
  STAGED, READY, CLEANUP, ABSENT
}
