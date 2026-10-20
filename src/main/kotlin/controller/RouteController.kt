package controller

import dto.RouteDto
import dto.Page
import domain.Route
import org.springframework.http.HttpStatus
import org.springframework.web.bind.annotation.*
import routes.ApiRoutes
import service.RouteService
import repository.RouteFilter
import repository.RouteTableSort

@RestController
@RequestMapping(ApiRoutes.ROUTES)
class RouteController(private val service: RouteService) {
  @GetMapping
  fun findAll(
    @RequestParam(defaultValue = "0") offset: Int,
    @RequestParam(defaultValue = "20") limit: Int
  ): Page<Route> = service.findAll(offset, limit).getOrThrow()

  @GetMapping(ApiRoutes.ROUTE_SEARCH)
  fun search(
    @RequestParam(defaultValue = "0") offset: Int,
    @RequestParam(defaultValue = "20") limit: Int,
    @RequestParam(defaultValue = "") name: String,
    @RequestParam(defaultValue = "") fromName: String,
    @RequestParam(defaultValue = "") toName: String,
    @RequestParam(defaultValue = "ID") sort: RouteTableSort,
    @RequestParam(defaultValue = "false") descending: Boolean
  ): Page<Route> = service.search(RouteFilter(name, fromName, toName), sort, descending, offset, limit).getOrThrow()

  @GetMapping("/{id}")
  fun findById(@PathVariable id: Int): Route = service.findById(id).getOrThrow()

  @PostMapping
  @ResponseStatus(HttpStatus.CREATED)
  fun create(@RequestBody data: RouteDto): Long = service.create(data).getOrThrow()

  @PutMapping("/{id}")
  fun update(@PathVariable id: Int, @RequestBody data: RouteDto): Long = service.update(id, data).getOrThrow()

  @DeleteMapping("/{id}")
  fun delete(@PathVariable id: Int): Long = service.delete(id).getOrThrow()
}
