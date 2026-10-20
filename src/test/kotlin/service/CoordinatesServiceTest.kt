package service

import domain.Coordinates
import domain.ErrorResult
import domain.ErrorType
import domain.SuccessResult
import dto.CoordinatesDto
import dto.Page
import entity.CoordinatesEntity
import org.mockito.kotlin.*
import org.springframework.context.ApplicationEventPublisher
import repository.CoordinatesRepository
import kotlin.test.*

class CoordinatesServiceTest {
  private val repository = mock<CoordinatesRepository>()
  private val events = mock<ApplicationEventPublisher>()
  private val service = CoordinatesService(repository, events)
  private val data = CoordinatesDto(1.5, 2.5)
  private val entity = mock<CoordinatesEntity> {
    on { id } doReturn 7L
    on { x } doReturn 1.5
    on { y } doReturn 2.5
  }

  @Test fun `find returns the mapped domain object`() {
    whenever(repository.findById(7)).thenReturn(entity)

    val result = service.findById(7)

    assertEquals(SuccessResult(Coordinates(7, 1.5, 2.5)), result)
    verify(repository).findById(7)
    verifyNoInteractions(events)
  }

  @Test fun `missing object returns a typed not found result`() {
    val id = 8L

    val result = service.findById(id)

    assertEquals(ErrorResult(listOf("Coordinates with id=8 not found"), ErrorType.NOT_FOUND), result)
    verifyNoInteractions(events)
  }

  @Test fun `create returns the id and publishes after the repository succeeds`() {
    whenever(repository.create(data)).thenReturn(7L)

    val result = service.create(data)

    assertEquals(SuccessResult(7L), result)
    inOrder(repository, events) {
      verify(repository).create(data)
      verify(events).publishEvent(DataChanged)
    }
  }

  @Test fun `failed create propagates the exception without publishing`() {
    val failure = IllegalStateException("Repository failure")
    whenever(repository.create(data)).thenThrow(failure)

    val error = assertFailsWith<IllegalStateException> { service.create(data) }

    assertSame(failure, error)
    verifyNoInteractions(events)
  }

  @Test fun `update returns the id and publishes after the repository succeeds`() {
    whenever(repository.update(7, data)).thenReturn(7L)

    val result = service.update(7, data)

    assertEquals(SuccessResult(7L), result)
    inOrder(repository, events) {
      verify(repository).update(7, data)
      verify(events).publishEvent(DataChanged)
    }
  }

  @Test fun `failed update propagates the exception without publishing`() {
    val failure = IllegalStateException("Repository failure")
    whenever(repository.update(7, data)).thenThrow(failure)

    val error = assertFailsWith<IllegalStateException> { service.update(7, data) }

    assertSame(failure, error)
    verifyNoInteractions(events)
  }

  @Test fun `delete returns the id and publishes after the repository succeeds`() {
    whenever(repository.deleteById(7)).thenReturn(7L)

    val result = service.delete(7)

    assertEquals(SuccessResult(7L), result)
    inOrder(repository, events) {
      verify(repository).deleteById(7)
      verify(events).publishEvent(DataChanged)
    }
  }

  @Test fun `failed delete propagates the exception without publishing`() {
    val failure = IllegalStateException("Repository failure")
    whenever(repository.deleteById(7)).thenThrow(failure)

    val error = assertFailsWith<IllegalStateException> { service.delete(7) }

    assertSame(failure, error)
    verifyNoInteractions(events)
  }

  @Test fun `list hides the lookahead row and preserves page parameters`() {
    val lookahead = mock<CoordinatesEntity>()
    whenever(repository.findAll(20, 2)).thenReturn(listOf(entity, lookahead))

    val result = service.findAll(20, 1)

    assertEquals(SuccessResult(Page(listOf(Coordinates(7, 1.5, 2.5)), 20, 1, true)), result)
    verify(repository).findAll(20, 2)
    verifyNoMoreInteractions(repository)
    verifyNoInteractions(lookahead, events)
  }

  @Test fun `list returns a complete page without a lookahead row`() {
    whenever(repository.findAll(0, 2)).thenReturn(listOf(entity))

    val result = service.findAll(0, 1)

    assertEquals(SuccessResult(Page(listOf(Coordinates(7, 1.5, 2.5)), 0, 1, false)), result)
  }

  @Test fun `list accepts an empty result`() {
    whenever(repository.findAll(0, 21)).thenReturn(emptyList())

    val result = service.findAll(0, 20)

    assertEquals(SuccessResult(Page(emptyList<Coordinates>(), 0, 20, false)), result)
  }

  @Test fun `list rejects invalid pagination before querying`() {
    val invalidPages = listOf(-1 to 20, 0 to 0, 0 to 101)

    val results = invalidPages.map { (offset, limit) -> service.findAll(offset, limit) }

    results.forEach { assertEquals(ErrorType.VALIDATION, assertIs<ErrorResult>(it).type) }
    verifyNoInteractions(repository, events)
  }

  @Test fun `create rejects both coordinate boundaries before writing`() {
    val invalid = CoordinatesDto(-558.0, -844.0)

    val result = service.create(invalid)

    assertEquals(ErrorResult(listOf("X must be greater than -558", "Y must be greater than -844"), ErrorType.VALIDATION), result)
    verifyNoInteractions(repository, events)
  }

  @Test fun `update rejects both coordinate boundaries before writing`() {
    val invalid = CoordinatesDto(-558.0, -844.0)

    val result = service.update(7, invalid)

    assertEquals(ErrorResult(listOf("X must be greater than -558", "Y must be greater than -844"), ErrorType.VALIDATION), result)
    verifyNoInteractions(repository, events)
  }

  @Test fun `NaN coordinates fail the same validation as invalid bounds`() {
    val invalid = CoordinatesDto(Double.NaN, Double.NaN)

    val result = service.create(invalid)

    assertEquals(ErrorResult(listOf("X must be greater than -558", "Y must be greater than -844"), ErrorType.VALIDATION), result)
    verifyNoInteractions(repository, events)
  }

  @Test fun `values immediately above both bounds are accepted`() {
    val valid = CoordinatesDto(Math.nextUp(-558.0), Math.nextUp(-844.0))
    whenever(repository.create(valid)).thenReturn(7L)

    val result = service.create(valid)

    assertEquals(SuccessResult(7L), result)
    verify(repository).create(valid)
  }
}
