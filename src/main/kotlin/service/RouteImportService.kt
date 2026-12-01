package service

import org.springframework.stereotype.Service
import repository.ImportRepository

enum class ImportMode { ATOMIC, SKIP_INVALID }

data class ImportIssue(val record: Int, val message: String)

data class ImportResult(
  val id: Long,
  val addedCount: Int,
  val skippedCount: Int = 0,
  val errors: List<ImportIssue> = emptyList()
)

@Service
class RouteImportService(
  private val writer: RouteImportWriter,
  private val imports: ImportRepository
) {
  fun template(): String = RouteImportCsv.header.joinToString(",") + "\r\n"

  fun importFile(bytes: ByteArray, mode: ImportMode = ImportMode.ATOMIC): ImportResult = when (mode) {
    ImportMode.ATOMIC -> writer.importAll(bytes)
    ImportMode.SKIP_INVALID -> importValidRecords(bytes)
  }

  private fun importValidRecords(bytes: ByteArray): ImportResult {
    RouteImportCsv.validateStructure(bytes)
    val stats = RouteImportCsv.foldRecords(bytes, ImportStats()) { stats, record, fields ->
      try {
        writer.importRecord(record, fields)
        stats.copy(addedCount = stats.addedCount + 1)
      } catch (error: InvalidImportRecord) {
        stats.copy(
          skippedCount = stats.skippedCount + 1,
          errors = if (stats.errors.size < 20) stats.errors + ImportIssue(record, error.detail) else stats.errors
        )
      }
    }
    val id = imports.record(stats.addedCount.takeIf { it > 0 })
    return ImportResult(id, stats.addedCount, stats.skippedCount, stats.errors)
  }

  private data class ImportStats(
    val addedCount: Int = 0,
    val skippedCount: Int = 0,
    val errors: List<ImportIssue> = emptyList()
  )
}
