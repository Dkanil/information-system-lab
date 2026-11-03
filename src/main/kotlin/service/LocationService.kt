package service

import dto.LocationDto
import dto.Page
import domain.Location
import domain.ActionResult
import domain.ErrorType
import domain.ErrorResult
import domain.SuccessResult
import org.springframework.context.ApplicationEventPublisher
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import repository.LocationRepository

@Service
@Transactional(readOnly = true)
class LocationService(private val repository: LocationRepository, private val events: ApplicationEventPublisher) {
  fun findAll(offset: Int, limit: Int, descending: Boolean): ActionResult<Page<Location>> {
    validatePage(offset, limit)?.let { return it }
    val items = repository.findAll(offset, limit + 1, descending)
    return SuccessResult(Page(items.take(limit).map { it.toDto() }, offset, limit, items.size > limit))
  }

  fun findByNameSubstring(substring: String, offset: Int, limit: Int, descending: Boolean): ActionResult<Page<Location>> {
    validatePage(offset, limit)?.let { return it }
    val items = repository.findByNameSubstring(substring, offset, limit + 1, descending)
    return SuccessResult(Page(items.take(limit).map { it.toDto() }, offset, limit, items.size > limit))
  }

  fun findById(id: Long): ActionResult<Location> {
    val entity = repository.findById(id)
      ?: return ErrorResult(listOf("Location with id=$id not found"), ErrorType.NOT_FOUND)
    return SuccessResult(entity.toDto())
  }

  @Transactional
  fun create(data: LocationDto): ActionResult<Long> {
    validate(data)?.let { return it }
    val id = repository.create(data)
    events.publishEvent(DataChanged)
    return SuccessResult(id)
  }

  @Transactional
  fun update(id: Long, data: LocationDto): ActionResult<Long> {
    validate(data)?.let { return it }
    val updatedId = repository.update(id, data)
    events.publishEvent(DataChanged)
    return SuccessResult(updatedId)
  }

  @Transactional
  fun delete(id: Long): ActionResult<Long> {
    val deletedId = repository.deleteById(id)
    events.publishEvent(DataChanged)
    return SuccessResult(deletedId)
  }

  private fun validate(data: LocationDto): ErrorResult? {
    if (!data.y.isFinite()) return ErrorResult(listOf("Y must be finite"), ErrorType.VALIDATION)
    if (data.name != null && data.name.length > 255) {
      return ErrorResult(listOf("Name must not exceed 255 characters"), ErrorType.VALIDATION)
    }
    return null
  }
}
