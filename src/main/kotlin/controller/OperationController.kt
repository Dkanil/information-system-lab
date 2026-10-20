package controller

import domain.Route
import dto.Page
import org.springframework.web.bind.annotation.*
import repository.RouteSortField
import routes.ApiRoutes
import service.RouteService

@RestController
@RequestMapping(ApiRoutes.OPERATIONS)
class OperationController(private val service: RouteService) {
  @DeleteMapping("/by-rating")
  fun deleteOneByRating(@RequestParam rating: Double): Long = service.deleteOneByRating(rating).getOrThrow()

  @GetMapping("/by-name")
  fun findByName(
    @RequestParam substring: String,
    @RequestParam(defaultValue = "0") offset: Int,
    @RequestParam(defaultValue = "20") limit: Int
  ): Page<Route> = service.findByName(substring, offset, limit).getOrThrow()

  @GetMapping("/by-rating")
  fun findByRating(
    @RequestParam rating: Double,
    @RequestParam(defaultValue = "0") offset: Int,
    @RequestParam(defaultValue = "20") limit: Int
  ): Page<Route> = service.findByRating(rating, offset, limit).getOrThrow()

  @GetMapping("/extreme")
  fun findExtreme(@RequestParam fromId: Long, @RequestParam toId: Long, @RequestParam shortest: Boolean): Route? =
    service.findExtreme(fromId, toId, shortest).getOrThrow()

  @GetMapping("/between")
  fun findBetween(
    @RequestParam fromId: Long,
    @RequestParam toId: Long,
    @RequestParam sort: RouteSortField,
    @RequestParam(defaultValue = "0") offset: Int,
    @RequestParam(defaultValue = "20") limit: Int
  ): Page<Route> = service.findBetween(fromId, toId, sort, offset, limit).getOrThrow()
}
