package service

import domain.ActionException
import domain.ErrorType
import domain.valueOrThrow
import dto.CoordinatesDto
import dto.LocationDto
import dto.RouteDto
import org.springframework.dao.DataIntegrityViolationException
import org.springframework.http.HttpStatus
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Isolation
import org.springframework.transaction.annotation.Propagation
import org.springframework.transaction.annotation.Transactional
import repository.ImportRepository
import java.sql.SQLException

@Service
class RouteImportWriter(
  private val coordinates: CoordinatesService,
  private val locations: LocationService,
  private val routes: RouteService,
  private val imports: ImportRepository
) {
  @Transactional(isolation = Isolation.SERIALIZABLE, rollbackFor = [Exception::class])
  fun importAll(bytes: ByteArray): ImportResult {
    val count = RouteImportCsv.foldRecords(bytes, 0) { count, record, fields ->
      addRoute(record, fields)
      count + 1
    }
    return ImportResult(imports.record(count), count)
  }

  @Transactional(propagation = Propagation.REQUIRES_NEW, isolation = Isolation.SERIALIZABLE)
  fun importRecord(record: Int, fields: Array<String>) {
    addRoute(record, fields)
  }

  private fun addRoute(record: Int, values: Array<String>) {
    val header = RouteImportCsv.header
    if (values.size != header.size) {
      throw InvalidImportRecord(record, "Expected ${header.size} columns, found ${values.size}")
    }
    val fields = header.zip(values).toMap()
    fun value(key: String) = fields.getValue(key)
    fun double(key: String) = value(key).toDoubleOrNull() ?: throw InvalidImportRecord(record, "Invalid number in $key")
    fun long(key: String) = value(key).toLongOrNull() ?: throw InvalidImportRecord(record, "Invalid integer in $key")
    fun location(prefix: String) = LocationDto(
      long("$prefix.x"),
      value("$prefix.y").toFloatOrNull() ?: throw InvalidImportRecord(record, "Invalid number in $prefix.y"),
      long("$prefix.z"), value("$prefix.name").ifEmpty { null }
    )
    try {
      val coords = coordinates.create(CoordinatesDto(double("coordinates.x"), double("coordinates.y"))).valueOrThrow()
      val from = locations.create(location("from")).valueOrThrow()
      val to = locations.create(location("to")).valueOrThrow()
      val distance = value("distance").takeIf { it.isNotEmpty() }?.let { double("distance") }
      routes.create(RouteDto(value("name"), coords, from, to, distance, double("rating"))).valueOrThrow()
    } catch (error: ActionException) {
      val status = if (error.error.type == ErrorType.CONFLICT) HttpStatus.CONFLICT else HttpStatus.BAD_REQUEST
      throw InvalidImportRecord(record, error.message.orEmpty(), status, error)
    } catch (error: RuntimeException) {
      throw when {
        error.hasSqlStateClass("22") ->
          InvalidImportRecord(record, "A value cannot be represented by the database", cause = error)
        error is DataIntegrityViolationException || error.hasSqlStateClass("23") ->
          InvalidImportRecord(record, "The data conflicts with database constraints", HttpStatus.CONFLICT, error)
        else -> error
      }
    }
  }

  private fun Throwable.hasSqlStateClass(stateClass: String): Boolean =
    generateSequence(this) { it.cause }.filterIsInstance<SQLException>().any { it.sqlState?.startsWith(stateClass) == true }
}
