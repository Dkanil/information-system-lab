package controller

import org.springframework.web.bind.annotation.*
import service.CacheLogging

@RestController
@RequestMapping("/api/admin/cache-logging")
class CacheLoggingController(private val logging: CacheLogging) {
  @PutMapping
  fun configure(@RequestParam enabled: Boolean): Map<String, Boolean> {
    logging.enabled = enabled
    return mapOf("enabled" to enabled)
  }
}
