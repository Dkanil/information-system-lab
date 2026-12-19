package service

import org.springframework.http.HttpStatus.NOT_FOUND
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Isolation
import org.springframework.transaction.annotation.Transactional
import org.springframework.transaction.interceptor.TransactionAspectSupport
import org.springframework.web.server.ResponseStatusException
import repository.ImportRepository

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
  private val imports: ImportRepository,
  private val storage: ImportStorage
) {
  fun template(): String = RouteImportCsv.header.joinToString(",") + "\r\n"

  @Transactional(isolation = Isolation.SERIALIZABLE)
  fun importFile(bytes: ByteArray): ImportResult {
    RouteImportCsv.validateStructure(bytes)
    val stats = RouteImportCsv.foldRecords(bytes, ImportStats()) { stats, row ->
      try {
        writer.importRecord(row)
        stats.copy(addedCount = stats.addedCount + 1)
      } catch (error: InvalidImportRecord) {
        if (TransactionAspectSupport.currentTransactionStatus().isRollbackOnly) throw error
        stats.copy(
          skippedCount = stats.skippedCount + 1,
          errors = if (stats.errors.size < 20) stats.errors + ImportIssue(row.number, error.detail) else stats.errors
        )
      }
    }
    val id = imports.record(stats.addedCount.takeIf { it > 0 })
    return ImportResult(id, stats.addedCount, stats.skippedCount, stats.errors)
  }

  @Transactional
  fun recordFailure() {
    imports.record(null)
  }

  fun download(id: Long): ByteArray {
    val key = imports.downloadKey(id) ?: throw ResponseStatusException(
      NOT_FOUND, "Import file not found"
    )
    return storage.read(key)
  }

  @Transactional(readOnly = true)
  fun history(offset: Int, limit: Int) = imports.history(offset, limit)

  private data class ImportStats(
    val addedCount: Int = 0,
    val skippedCount: Int = 0,
    val errors: List<ImportIssue> = emptyList()
  )
}
