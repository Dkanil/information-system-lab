package controller

import dto.CoordinatesDto
import dto.Page
import domain.Coordinates
import org.springframework.http.HttpStatus
import org.springframework.web.bind.annotation.*
import routes.ApiRoutes
import service.CoordinatesService

@RestController
@RequestMapping(ApiRoutes.COORDINATES)
class CoordinatesController(private val service: CoordinatesService) {
  @GetMapping
  fun findAll(
    @RequestParam(defaultValue = "0") offset: Int,
    @RequestParam(defaultValue = "20") limit: Int
  ): Page<Coordinates> = service.findAll(offset, limit).getOrThrow()

  @GetMapping("/{id}")
  fun findById(@PathVariable id: Long): Coordinates = service.findById(id).getOrThrow()

  @PostMapping
  @ResponseStatus(HttpStatus.CREATED)
  fun create(@RequestBody data: CoordinatesDto): Long = service.create(data).getOrThrow()

  @PutMapping("/{id}")
  fun update(@PathVariable id: Long, @RequestBody data: CoordinatesDto): Long = service.update(id, data).getOrThrow()

  @DeleteMapping("/{id}")
  fun delete(@PathVariable id: Long): Long = service.delete(id).getOrThrow()
}
