package service

import domain.ImportResult
import org.springframework.core.env.Environment
import org.springframework.http.HttpStatus.SERVICE_UNAVAILABLE
import org.springframework.scheduling.annotation.Scheduled
import org.springframework.stereotype.Component
import org.springframework.transaction.support.TransactionSynchronization
import org.springframework.transaction.support.TransactionSynchronizationManager
import org.springframework.web.server.ResponseStatusException
import repository.ImportRepository
import java.util.UUID
import java.util.logging.Level
import java.util.logging.Logger

@Component
class ImportTransactionManager(
  private val imports: ImportRepository,
  private val routes: RouteImportService,
  private val storage: ImportStorage,
  env: Environment
) {
  private val storageRequired = env.getProperty("IMPORT_STORAGE_REQUIRED", "true").toBooleanStrict()
  private val logger = Logger.getLogger(javaClass.name)

  fun execute(csv: ByteArray): ImportResult {
    val key = UUID.randomUUID().toString()
    val id = imports.reserve(key)
    while (true) {
      val outcome = TransactionOutcome()
      val result = try {
        routes.importFile(id, csv) { bytes ->
          TransactionSynchronizationManager.registerSynchronization(outcome)
          val stored = storeFile(key, bytes)
//        throw RuntimeException("Demo exception")
          stored
        }
      } catch (error: Exception) {
        if (outcome.rolledBack) {
          runCatching { storage.remove(key) }.onFailure(error::addSuppressed)
        }
        cleanup(id)
        throw error
      }
      cleanup(id)
      return result
    }
  }

  @Scheduled(fixedDelay = 30000)
  fun reconcile() = imports.recoverableIds().forEach(::cleanup)

  private fun cleanup(id: Long) {
    try {
      routes.cleanupFile(id, ::removeFile)
    } catch (error: Exception) {
      logger.log(Level.WARNING, "Import $id awaits reconciliation", error)
    }
  }

  private fun removeFile(key: String): Boolean = try {
    storage.remove(key)
    true
  } catch (error: Exception) {
    logger.log(Level.WARNING, "Could not remove $key, will retry", error)
    false
  }

  private fun storeFile(key: String, csv: ByteArray): Boolean = try {
    storage.put(key, csv)
    true
  } catch (error: Exception) {
    if (storageRequired) throw ResponseStatusException(SERVICE_UNAVAILABLE, "Storage unavailable", error)
    logger.log(Level.WARNING, "Optional storage unavailable for $key", error)
    false
  }

  private class TransactionOutcome : TransactionSynchronization {
    var rolledBack: Boolean = false
      private set

    override fun afterCompletion(status: Int) {
      rolledBack = status == TransactionSynchronization.STATUS_ROLLED_BACK
    }
  }
}
