package service

import dto.Page
import dto.RouteDto
import domain.Route
import domain.ActionResult
import domain.ErrorResult
import domain.SuccessResult
import jakarta.persistence.EntityNotFoundException
import org.springframework.context.ApplicationEventPublisher
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Isolation
import org.springframework.transaction.annotation.Transactional
import repository.*

@Service
@Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
class RouteService(
  private val repository: RouteRepository,
  private val coordinates: CoordinatesRepository,
  private val locations: LocationRepository,
  private val events: ApplicationEventPublisher
) {
  fun findAll(offset: Int, limit: Int): ActionResult<Page<Route>> {
    validatePage(offset, limit)?.let { return it }
    val items = repository.findAll(offset, limit + 1)
    return SuccessResult(Page(items.take(limit).map { it.toDomain() }, offset, limit, items.size > limit))
  }

  fun search(filter: RouteFilter, sort: RouteTableSort, descending: Boolean, offset: Int, limit: Int): ActionResult<Page<Route>> {
    validatePage(offset, limit)?.let { return it }
    val items = repository.search(filter, sort, descending, offset, limit + 1)
    return SuccessResult(Page(items.take(limit).map { it.toDomain() }, offset, limit, items.size > limit))
  }

  fun findById(id: Int): ActionResult<Route> = SuccessResult(
    repository.findById(id)?.toDomain() ?: throw EntityNotFoundException("Route with id=$id not found")
  )

  @Transactional
  fun create(data: RouteDto): ActionResult<Long> {
    validate(data)?.let { return it }
    val id = repository.create(data)
    events.publishEvent(DataChanged)
    return SuccessResult(id)
  }

  @Transactional
  fun update(id: Int, data: RouteDto): ActionResult<Long> {
    validate(data)?.let { return it }
    val updatedId = repository.update(id, data)
    events.publishEvent(DataChanged)
    return SuccessResult(updatedId)
  }

  @Transactional
  fun delete(id: Int): ActionResult<Long> {
    val deletedId = repository.deleteById(id)
    events.publishEvent(DataChanged)
    return SuccessResult(deletedId)
  }

  @Transactional
  fun deleteOneByRating(rating: Double): ActionResult<Long> {
    val id = repository.deleteOneByRating(rating)
    events.publishEvent(DataChanged)
    return SuccessResult(id)
  }

  fun findByName(substring: String, offset: Int, limit: Int): ActionResult<Page<Route>> {
    validatePage(offset, limit)?.let { return it }
    val items = repository.findByNameSubstring(substring, offset, limit + 1)
    return SuccessResult(Page(items.take(limit).map { it.toDomain() }, offset, limit, items.size > limit))
  }

  fun findByRating(rating: Double, offset: Int, limit: Int): ActionResult<Page<Route>> {
    validatePage(offset, limit)?.let { return it }
    val items = repository.findByRatingGreaterThan(rating, offset, limit + 1)
    return SuccessResult(Page(items.take(limit).map { it.toDomain() }, offset, limit, items.size > limit))
  }

  fun findExtreme(fromId: Long, toId: Long, shortest: Boolean): ActionResult<Route?> {
    validateLocations(fromId, toId)?.let { return it }
    return SuccessResult(repository.findExtremeBetweenLocations(fromId, toId, shortest)?.toDomain())
  }

  fun findBetween(fromId: Long, toId: Long, sort: RouteSortField, offset: Int, limit: Int): ActionResult<Page<Route>> {
    validatePage(offset, limit)?.let { return it }
    validateLocations(fromId, toId)?.let { return it }
    val items = repository.findBetweenLocationsSorted(fromId, toId, sort, offset, limit + 1)
    return SuccessResult(Page(items.take(limit).map { it.toDomain() }, offset, limit, items.size > limit))
  }

  private fun validate(data: RouteDto): ErrorResult? {
    val errors = mutableListOf<String>()
    if (data.name.isEmpty() || data.name.length > 255) {
      errors.add("Name must contain 1 to 255 characters")
    }
    if (data.distance != null && !(data.distance > 1)) {
      errors.add("Distance must be greater than 1 or empty")
    }
    if (!(data.rating > 0)) errors.add("Rating must be greater than 0")
    if (errors.isNotEmpty()) return ErrorResult(errors)
    if (coordinates.findById(data.coordinatesId) == null) {
      return ErrorResult(listOf("Coordinates with id=${data.coordinatesId} not found"))
    }
    return validateLocations(data.fromId, data.toId)
  }

  private fun validateLocations(fromId: Long, toId: Long): ErrorResult? {
    val errors = mutableListOf<String>()
    if (locations.findById(fromId) == null) errors.add("Location with id=$fromId not found")
    if (locations.findById(toId) == null) errors.add("Location with id=$toId not found")
    return if (errors.isEmpty()) null else ErrorResult(errors)
  }
}
