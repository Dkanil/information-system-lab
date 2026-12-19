package controller

import domain.ImportResult
import jakarta.servlet.http.HttpServletRequest
import org.springframework.http.ContentDisposition
import org.springframework.http.HttpStatus.BAD_REQUEST
import org.springframework.http.HttpStatus.PAYLOAD_TOO_LARGE
import org.springframework.http.MediaType
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.RestController
import org.springframework.web.server.ResponseStatusException
import service.ImportTransactionManager
import service.RouteImportService

@RestController
@RequestMapping("/imports")
class ImportController(
  private val service: RouteImportService,
  private val coordinator: ImportTransactionManager
) {
  @GetMapping("/template")
  fun template(): ResponseEntity<String> = ResponseEntity.ok()
    .contentType(MediaType("text", "csv", Charsets.UTF_8))
    .headers { it.contentDisposition = ContentDisposition.attachment().filename("routes-template.csv").build() }
    .body(service.template())

  @PostMapping(consumes = ["text/csv"])
  fun upload(request: HttpServletRequest): ImportResult {
    val maxBytes = 5 * 1024 * 1024
    val bytes = try {
      request.inputStream.readNBytes(maxBytes + 1).also {
        if (it.size > maxBytes) throw ResponseStatusException(PAYLOAD_TOO_LARGE, "CSV exceeds 5 MiB")
      }
    } catch (error: Exception) {
      runCatching { service.recordFailure() }.onFailure(error::addSuppressed)
      throw error
    }
    return coordinator.execute(bytes)
  }

  @GetMapping("/{id}/file")
  fun file(@PathVariable id: Long): ResponseEntity<ByteArray> = ResponseEntity.ok()
    .contentType(MediaType("text", "csv", Charsets.UTF_8))
    .headers { it.contentDisposition = ContentDisposition.attachment().filename("import-$id.csv").build() }
    .body(service.download(id))

  @GetMapping
  fun history(@RequestParam(defaultValue = "0") offset: Int, @RequestParam(defaultValue = "20") limit: Int) =
    if (offset >= 0 && limit in 1..101) service.history(offset, limit)
    else throw ResponseStatusException(BAD_REQUEST, "Invalid page")
}
