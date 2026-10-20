package controller

import dto.LocationDto
import dto.Page
import domain.Location
import org.springframework.http.HttpStatus
import org.springframework.web.bind.annotation.*
import routes.ApiRoutes
import service.LocationService

@RestController
@RequestMapping(ApiRoutes.LOCATIONS)
class LocationController(private val service: LocationService) {
  @GetMapping
  fun findAll(
    @RequestParam(defaultValue = "0") offset: Int,
    @RequestParam(defaultValue = "20") limit: Int,
    @RequestParam(defaultValue = "false") descending: Boolean
  ): Page<Location> = service.findAll(offset, limit, descending).getOrThrow()

  @GetMapping(ApiRoutes.LOCATION_NAME_SEARCH)
  fun findByNameSubstring(
    @RequestParam substring: String,
    @RequestParam(defaultValue = "0") offset: Int,
    @RequestParam(defaultValue = "20") limit: Int,
    @RequestParam(defaultValue = "false") descending: Boolean
  ): Page<Location> = service.findByNameSubstring(substring, offset, limit, descending).getOrThrow()

  @GetMapping("/{id}")
  fun findById(@PathVariable id: Long): Location = service.findById(id).getOrThrow()

  @PostMapping
  @ResponseStatus(HttpStatus.CREATED)
  fun create(@RequestBody data: LocationDto): Long = service.create(data).getOrThrow()

  @PutMapping("/{id}")
  fun update(@PathVariable id: Long, @RequestBody data: LocationDto): Long = service.update(id, data).getOrThrow()

  @DeleteMapping("/{id}")
  fun delete(@PathVariable id: Long): Long = service.delete(id).getOrThrow()
}
