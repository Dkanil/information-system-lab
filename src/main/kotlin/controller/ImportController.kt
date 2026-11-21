package controller

import jakarta.servlet.http.HttpServletRequest
import org.springframework.http.HttpStatus
import org.springframework.web.bind.annotation.*
import org.springframework.web.server.ResponseStatusException
import repository.ImportRepository
import service.ImportResult
import service.RouteImportService

@RestController
@RequestMapping("/api/imports")
class ImportController(private val service: RouteImportService, private val imports: ImportRepository) {
  @PostMapping(consumes = ["text/csv"])
  fun upload(request: HttpServletRequest): ImportResult = try {
    val maxBytes = 5 * 1024 * 1024
    val bytes = request.inputStream.readNBytes(maxBytes + 1)
    if (bytes.size > maxBytes) throw ResponseStatusException(HttpStatus.PAYLOAD_TOO_LARGE, "CSV exceeds 5 MiB")
    service.importFile(bytes)
  } catch (error: Exception) {
    // The data transaction has rolled back, so the failure needs its own transaction.
    imports.record(null)
    throw error
  }

  @GetMapping
  fun history(@RequestParam(defaultValue = "0") offset: Int, @RequestParam(defaultValue = "20") limit: Int) =
    if (offset >= 0 && limit in 1..101) imports.history(offset, limit)
    else throw ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid page")
}
