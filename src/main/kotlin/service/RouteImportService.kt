package service

import com.opencsv.CSVReaderBuilder
import com.opencsv.RFC4180ParserBuilder
import domain.ActionException
import domain.ErrorType
import domain.valueOrThrow
import dto.CoordinatesDto
import dto.LocationDto
import dto.RouteDto
import org.springframework.http.HttpStatus
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Isolation
import org.springframework.transaction.annotation.Transactional
import org.springframework.web.server.ResponseStatusException
import repository.ImportRepository
import java.io.IOException
import java.io.InputStreamReader

data class ImportResult(val id: Long, val addedCount: Int)

@Service
class RouteImportService(
  private val coordinates: CoordinatesService,
  private val locations: LocationService,
  private val routes: RouteService,
  private val imports: ImportRepository
) {
  private val header = listOf("name", "coordinates.x", "coordinates.y", "from.x", "from.y", "from.z",
    "from.name", "to.x", "to.y", "to.z", "to.name", "distance", "rating")

  @Transactional(isolation = Isolation.SERIALIZABLE, rollbackFor = [Exception::class])
  fun importFile(bytes: ByteArray): ImportResult {
    val csv = InputStreamReader(bytes.inputStream(), Charsets.UTF_8.newDecoder()).buffered()
    var count = 0
    try {
      csv.mark(1)
      if (csv.read() != 0xFEFF) csv.reset()
      val reader = CSVReaderBuilder(csv)
        .withCSVParser(RFC4180ParserBuilder().build())
        .withVerifyReader(false)
        .withMultilineLimit(1024)
        .build()
      reader.use { rows ->
        if (rows.readNext()?.toList() != header) {
          throw ResponseStatusException(HttpStatus.BAD_REQUEST, "Expected CSV header: ${header.joinToString(",")}")
        }
        while (true) {
          val fields = rows.readNext() ?: break
          if (fields.size != header.size) invalid(count + 2, "Expected ${header.size} columns, found ${fields.size}")
          addRoute(header.zip(fields).toMap(), count + 2)
          count++
        }
      }
    } catch (error: IOException) {
      invalid(count + 2, "Malformed CSV or invalid UTF-8")
    }
    if (count == 0) throw ResponseStatusException(HttpStatus.BAD_REQUEST, "CSV contains no routes")
    return ImportResult(imports.record(count), count)
  }

  private fun addRoute(fields: Map<String, String>, record: Int) {
    fun value(key: String) = fields.getValue(key)
    fun double(key: String) = value(key).toDoubleOrNull() ?: invalid(record, "Invalid number in $key")
    fun long(key: String) = value(key).toLongOrNull() ?: invalid(record, "Invalid integer in $key")
    fun location(prefix: String) = LocationDto(
      long("$prefix.x"), value("$prefix.y").toFloatOrNull() ?: invalid(record, "Invalid number in $prefix.y"),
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
      throw ResponseStatusException(status, "CSV record $record: ${error.message}", error)
    }
  }

  private fun invalid(record: Int, message: String): Nothing =
    throw ResponseStatusException(HttpStatus.BAD_REQUEST, "CSV record $record: $message")
}
