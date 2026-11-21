package service

import dto.Page
import dto.RouteDto
import domain.Route
import domain.ActionResult
import domain.ErrorType
import domain.ErrorResult
import domain.SuccessResult
import org.springframework.context.ApplicationEventPublisher
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Isolation
import org.springframework.transaction.annotation.Transactional
import repository.CoordinatesRepository
import repository.LocationRepository
import repository.RouteFilter
import repository.RouteRepository
import repository.RouteSortField
import repository.RouteTableSort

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
    return SuccessResult(Page(items.take(limit).map { it.toDto() }, offset, limit, items.size > limit))
  }

  fun search(filter: RouteFilter, sort: RouteTableSort, descending: Boolean, offset: Int, limit: Int): ActionResult<Page<Route>> {
    validatePage(offset, limit)?.let { return it }
    val items = repository.search(filter, sort, descending, offset, limit + 1)
    return SuccessResult(Page(items.take(limit).map { it.toDto() }, offset, limit, items.size > limit))
  }

  fun findById(id: Int): ActionResult<Route> {
    val entity = repository.findById(id)
      ?: return ErrorResult(listOf("Route with id=$id not found"), ErrorType.NOT_FOUND)
    return SuccessResult(entity.toDto())
  }

  @Transactional(isolation = Isolation.SERIALIZABLE)
  fun create(data: RouteDto): ActionResult<Long> {
    validate(data, null)?.let { return it }
    val id = repository.create(data)
    events.publishEvent(DataChanged)
    return SuccessResult(id)
  }

  @Transactional(isolation = Isolation.SERIALIZABLE)
  fun update(id: Int, data: RouteDto): ActionResult<Long> {
    validate(data, id)?.let { return it }
    val updatedId = repository.update(id, data)
    events.publishEvent(DataChanged)
    return SuccessResult(updatedId)
  }

  @Transactional(isolation = Isolation.SERIALIZABLE)
  fun delete(id: Int): ActionResult<Long> {
    val deletedId = repository.deleteById(id)
    events.publishEvent(DataChanged)
    return SuccessResult(deletedId)
  }

  @Transactional(isolation = Isolation.SERIALIZABLE)
  fun deleteOneByRating(rating: Double): ActionResult<Long> {
    val id = repository.deleteOneByRating(rating)
    events.publishEvent(DataChanged)
    return SuccessResult(id)
  }

  fun findByName(substring: String, offset: Int, limit: Int): ActionResult<Page<Route>> {
    validatePage(offset, limit)?.let { return it }
    val items = repository.findByNameSubstring(substring, offset, limit + 1)
    return SuccessResult(Page(items.take(limit).map { it.toDto() }, offset, limit, items.size > limit))
  }

  fun findByRating(rating: Double, offset: Int, limit: Int): ActionResult<Page<Route>> {
    validatePage(offset, limit)?.let { return it }
    val items = repository.findByRatingGreaterThan(rating, offset, limit + 1)
    return SuccessResult(Page(items.take(limit).map { it.toDto() }, offset, limit, items.size > limit))
  }

  fun findExtreme(fromId: Long, toId: Long, shortest: Boolean): ActionResult<Route?> {
    validateLocations(fromId, toId)?.let { return it }
    return SuccessResult(repository.findExtremeBetweenLocations(fromId, toId, shortest)?.toDto())
  }

  fun findBetween(fromId: Long, toId: Long, sort: RouteSortField, offset: Int, limit: Int): ActionResult<Page<Route>> {
    validatePage(offset, limit)?.let { return it }
    validateLocations(fromId, toId)?.let { return it }
    val items = repository.findBetweenLocationsSorted(fromId, toId, sort, offset, limit + 1)
    return SuccessResult(Page(items.take(limit).map { it.toDto() }, offset, limit, items.size > limit))
  }

  private fun validate(data: RouteDto, exceptId: Int?): ErrorResult? {
    val errors = mutableListOf<String>()
    if (data.name.isEmpty() || data.name.length > 255) {
      errors.add("Name must contain 1 to 255 characters")
    }
    if (data.distance != null && !(data.distance > 1)) {
      errors.add("Distance must be greater than 1 or empty")
    } else if (data.distance != null && !data.distance.isFinite()) {
      errors.add("Distance must be finite or empty")
    }
    if (!(data.rating > 0)) errors.add("Rating must be greater than 0")
    else if (!data.rating.isFinite()) errors.add("Rating must be finite")
    if (errors.isNotEmpty()) return ErrorResult(errors, ErrorType.VALIDATION)
    if (coordinates.findById(data.coordinatesId) == null) {
      return ErrorResult(listOf("Coordinates with id=${data.coordinatesId} not found"), ErrorType.VALIDATION)
    }
    validateLocations(data.fromId, data.toId)?.let { return it }
    if (repository.nameExists(data.name, exceptId)) {
      return ErrorResult(listOf("Route name is already in use"), ErrorType.CONFLICT)
    }
    return null
  }

  private fun validateLocations(fromId: Long, toId: Long): ErrorResult? {
    val errors = mutableListOf<String>()
    if (locations.findById(fromId) == null) errors.add("Location with id=$fromId not found")
    if (locations.findById(toId) == null) errors.add("Location with id=$toId not found")
    return if (errors.isEmpty()) null else ErrorResult(errors, ErrorType.VALIDATION)
  }
}
