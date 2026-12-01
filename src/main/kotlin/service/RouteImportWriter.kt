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
import org.springframework.web.server.ResponseStatusException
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
    val count = RouteImportCsv.foldRecords(bytes, 0) { count, row ->
      addRoute(row)
      count + 1
    }
    return ImportResult(imports.record(count), count)
  }

  @Transactional(propagation = Propagation.REQUIRES_NEW, isolation = Isolation.SERIALIZABLE)
  fun importRecord(row: RouteImportRow) {
    addRoute(row)
  }

  private fun addRoute(row: RouteImportRow) {
    val record = row.number
    if (row.values.size != row.columns.size) {
      throw InvalidImportRecord(record, "Expected ${row.columns.size} columns, found ${row.values.size}")
    }
    val fields = row.columns.zip(row.values).toMap()
    fun value(key: String) = fields.getValue(key)
    fun double(key: String) = value(key).toDoubleOrNull() ?: throw InvalidImportRecord(record, "Invalid number in $key")
    fun long(key: String) = value(key).toLongOrNull() ?: throw InvalidImportRecord(record, "Invalid integer in $key")

    fun relatedId(prefix: String, required: List<String>, optional: List<String> = emptyList(), create: () -> Long): Long {
      val idField = "$prefix.id"
      val id = fields[idField].orEmpty()
      val requiredFields = required.map { "$prefix.$it" }
      if (id.isNotEmpty()) {
        if (requiredFields.any { value(it).isNotEmpty() } || optional.any { value("$prefix.$it").isNotEmpty() }) {
          throw InvalidImportRecord(record, "Provide either $idField or $prefix fields for creation")
        }
        return id.toLongOrNull()?.takeIf { it > 0 }
          ?: throw InvalidImportRecord(record, "$idField must be a positive integer")
      }
      val missing = requiredFields.filter { value(it).isEmpty() }
      if (missing.isNotEmpty()) {
        throw InvalidImportRecord(record, "Provide $idField or fill in ${missing.joinToString(", ")}")
      }
      return create()
    }

    fun locationId(prefix: String) = relatedId(prefix, listOf("x", "y", "z"), listOf("name")) {
      val y = value("$prefix.y").toFloatOrNull() ?: throw InvalidImportRecord(record, "Invalid number in $prefix.y")
      locations.create(LocationDto(long("$prefix.x"), y, long("$prefix.z"), value("$prefix.name").ifEmpty { null }))
        .valueOrThrow()
    }

    try {
      val coords = relatedId("coordinates", listOf("x", "y")) {
        coordinates.create(CoordinatesDto(double("coordinates.x"), double("coordinates.y"))).valueOrThrow()
      }
      val from = locationId("from")
      val to = locationId("to")
      val distance = value("distance").takeIf { it.isNotEmpty() }?.let { double("distance") }
      routes.create(RouteDto(value("name"), coords, from, to, distance, double("rating"))).valueOrThrow()
    } catch (error: ActionException) {
      val status = if (error.error.type == ErrorType.CONFLICT) HttpStatus.CONFLICT else HttpStatus.BAD_REQUEST
      throw InvalidImportRecord(record, error.message.orEmpty(), status, error)
    } catch (error: ResponseStatusException) {
      if (error is InvalidImportRecord || error.statusCode != HttpStatus.BAD_REQUEST) throw error
      throw InvalidImportRecord(record, error.reason ?: "Invalid route data", cause = error)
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
