package service

import dto.CoordinatesDto
import dto.Page
import domain.Coordinates
import domain.ActionResult
import domain.ErrorType
import domain.ErrorResult
import domain.SuccessResult
import org.springframework.context.ApplicationEventPublisher
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import repository.CoordinatesRepository

@Service
@Transactional(readOnly = true)
class CoordinatesService(private val repository: CoordinatesRepository, private val events: ApplicationEventPublisher) {
  fun findAll(offset: Int, limit: Int): ActionResult<Page<Coordinates>> {
    validatePage(offset, limit)?.let { return it }
    val items = repository.findAll(offset, limit + 1)
    return SuccessResult(Page(items.take(limit).map { it.toDto() }, offset, limit, items.size > limit))
  }

  fun findById(id: Long): ActionResult<Coordinates> {
    val entity = repository.findById(id)
      ?: return ErrorResult(listOf("Coordinates with id=$id not found"), ErrorType.NOT_FOUND)
    return SuccessResult(entity.toDto())
  }

  @Transactional
  fun create(data: CoordinatesDto): ActionResult<Long> {
    validate(data)?.let { return it }
    val id = repository.create(data)
    events.publishEvent(DataChanged)
    return SuccessResult(id)
  }

  @Transactional
  fun update(id: Long, data: CoordinatesDto): ActionResult<Long> {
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

  private fun validate(data: CoordinatesDto): ErrorResult? {
    val errors = mutableListOf<String>()
    if (!(data.x > -558)) errors.add("X must be greater than -558")
    else if (!data.x.isFinite()) errors.add("X must be finite")
    if (!(data.y > -844)) errors.add("Y must be greater than -844")
    else if (!data.y.isFinite()) errors.add("Y must be finite")
    return if (errors.isEmpty()) null else ErrorResult(errors, ErrorType.VALIDATION)
  }
}
