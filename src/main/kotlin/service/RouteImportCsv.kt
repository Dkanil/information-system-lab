package service

import com.opencsv.CSVReaderBuilder
import com.opencsv.RFC4180ParserBuilder
import com.opencsv.exceptions.CsvValidationException
import org.springframework.http.HttpStatus
import org.springframework.web.server.ResponseStatusException
import java.io.IOException
import java.io.InputStreamReader

internal class InvalidImportRecord(
  record: Int,
  val detail: String,
  status: HttpStatus = HttpStatus.BAD_REQUEST,
  cause: Throwable? = null
) : ResponseStatusException(status, "CSV record $record: $detail", cause)

class RouteImportRow internal constructor(val number: Int, val columns: List<String>, val values: Array<String>)

internal object RouteImportCsv {
  val header = listOf("name", "coordinates.x", "coordinates.y", "from.x", "from.y", "from.z",
    "from.name", "to.x", "to.y", "to.z", "to.name", "distance", "rating", "coordinates.id", "from.id", "to.id")

  fun validateStructure(bytes: ByteArray) {
    readRecords(bytes) { _, records -> records.count() }
  }

  fun <T> foldRecords(bytes: ByteArray, initial: T, operation: (T, RouteImportRow) -> T): T =
    readRecords(bytes) { columns, records ->
      records.foldIndexed(initial) { index, accumulator, fields ->
        operation(accumulator, RouteImportRow(index + 1, columns, fields))
      }
    }

  private fun <T> readRecords(bytes: ByteArray, read: (List<String>, Sequence<Array<String>>) -> T): T =
    InputStreamReader(bytes.inputStream(), Charsets.UTF_8.newDecoder()).buffered().use { csv ->
      CSVReaderBuilder(csv)
        .withCSVParser(RFC4180ParserBuilder().build())
        .withVerifyReader(false)
        .withMultilineLimit(1024)
        .build().use { rows ->
          fun readNext(): Array<String>? = try {
            rows.readNext()
          } catch (error: IOException) {
            throw malformed(rows.recordsRead, error)
          } catch (error: CsvValidationException) {
            throw malformed(rows.recordsRead, error)
          }
          val columns = readNext()?.toList()
          if (columns == null || (columns != header)) {
            throw ResponseStatusException(HttpStatus.BAD_REQUEST, "Expected CSV header: ${header.joinToString(",")}")
          }
          val result = read(columns, generateSequence { readNext() })
          if (rows.recordsRead == 1L) throw ResponseStatusException(HttpStatus.BAD_REQUEST, "CSV contains no routes")
          result
        }
    }

  private fun malformed(record: Long, cause: Exception): ResponseStatusException {
    val position = if (record == 0L) "CSV header" else "CSV record $record"
    return ResponseStatusException(HttpStatus.BAD_REQUEST, "$position: Malformed CSV or invalid UTF-8", cause)
  }
}
