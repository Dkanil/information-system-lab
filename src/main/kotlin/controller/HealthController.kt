package controller

import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.RestController
import routes.ApiRoutes

@RestController
class HealthController {
  @GetMapping(ApiRoutes.HEALTH)
  fun health(): Map<String, String> = mapOf("status" to "UP")
}
