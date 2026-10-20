package service

import domain.Location
import domain.ErrorResult
import domain.ErrorType
import domain.SuccessResult
import dto.LocationDto
import dto.Page
import entity.LocationEntity
import org.mockito.kotlin.*
import org.springframework.context.ApplicationEventPublisher
import repository.LocationRepository
import kotlin.test.*

class LocationServiceTest {
  private val repository = mock<LocationRepository>()
  private val events = mock<ApplicationEventPublisher>()
  private val service = LocationService(repository, events)
  private val data = LocationDto(Long.MIN_VALUE, 2.5f, Long.MAX_VALUE, null)
  private val entity = mock<LocationEntity> {
    on { id } doReturn 7L
    on { x } doReturn Long.MIN_VALUE
    on { y } doReturn 2.5f
    on { z } doReturn Long.MAX_VALUE
    on { name } doReturn null
  }

  @Test fun `find returns the mapped domain object`() {
    whenever(repository.findById(7)).thenReturn(entity)

    val result = service.findById(7)

    assertEquals(SuccessResult(Location(7, Long.MIN_VALUE, 2.5f, Long.MAX_VALUE, null)), result)
    verify(repository).findById(7)
    verifyNoInteractions(events)
  }

  @Test fun `missing object returns a typed not found result`() {
    val id = 8L

    val result = service.findById(id)

    assertEquals(ErrorResult(listOf("Location with id=8 not found"), ErrorType.NOT_FOUND), result)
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
    val lookahead = mock<LocationEntity>()
    whenever(repository.findAll(20, 2, false)).thenReturn(listOf(entity, lookahead))

    val result = service.findAll(20, 1, false)

    assertEquals(SuccessResult(Page(listOf(Location(7, Long.MIN_VALUE, 2.5f, Long.MAX_VALUE, null)), 20, 1, true)), result)
    verify(repository).findAll(20, 2, false)
    verifyNoMoreInteractions(repository)
    verifyNoInteractions(lookahead, events)
  }

  @Test fun `list returns a complete page without a lookahead row`() {
    whenever(repository.findAll(0, 2, false)).thenReturn(listOf(entity))

    val result = service.findAll(0, 1, false)

    assertEquals(SuccessResult(Page(listOf(Location(7, Long.MIN_VALUE, 2.5f, Long.MAX_VALUE, null)), 0, 1, false)), result)
  }

  @Test fun `list accepts an empty result`() {
    whenever(repository.findAll(0, 21, false)).thenReturn(emptyList())

    val result = service.findAll(0, 20, false)

    assertEquals(SuccessResult(Page(emptyList<Location>(), 0, 20, false)), result)
  }

  @Test fun `list rejects invalid pagination before querying`() {
    val invalidPages = listOf(-1 to 20, 0 to 0, 0 to 101)

    val results = invalidPages.map { (offset, limit) -> service.findAll(offset, limit, false) }

    results.forEach { assertEquals(ErrorType.VALIDATION, assertIs<ErrorResult>(it).type) }
    verifyNoInteractions(repository, events)
  }

  @Test fun `create rejects an overlong name before writing`() {
    val invalid = data.copy(name = "a".repeat(256))

    val result = service.create(invalid)

    assertEquals(ErrorResult(listOf("Name must not exceed 255 characters"), ErrorType.VALIDATION), result)
    verifyNoInteractions(repository, events)
  }

  @Test fun `update rejects an overlong name before writing`() {
    val invalid = data.copy(name = "a".repeat(256))

    val result = service.update(7, invalid)

    assertEquals(ErrorResult(listOf("Name must not exceed 255 characters"), ErrorType.VALIDATION), result)
    verifyNoInteractions(repository, events)
  }

  @Test fun `name at the varchar boundary is accepted`() {
    val valid = data.copy(name = "a".repeat(255))
    whenever(repository.create(valid)).thenReturn(7L)

    val result = service.create(valid)

    assertEquals(SuccessResult(7L), result)
    verify(repository).create(valid)
  }

  @Test fun `name search passes literal substring and hides lookahead`() {
    val lookahead = mock<LocationEntity>()
    whenever(repository.findByNameSubstring("%_", 20, 2, true)).thenReturn(listOf(entity, lookahead))

    val result = service.findByNameSubstring("%_", 20, 1, true)

    assertEquals(SuccessResult(Page(listOf(Location(7, Long.MIN_VALUE, 2.5f, Long.MAX_VALUE, null)), 20, 1, true)), result)
    verify(repository).findByNameSubstring("%_", 20, 2, true)
    verify(repository, never()).findAll(any(), any(), any())
    verifyNoInteractions(lookahead)
  }

  @Test fun `name search returns the final page`() {
    whenever(repository.findByNameSubstring("", 0, 21, false)).thenReturn(listOf(entity))

    val result = service.findByNameSubstring("", 0, 20, false)

    assertEquals(SuccessResult(Page(listOf(Location(7, Long.MIN_VALUE, 2.5f, Long.MAX_VALUE, null)), 0, 20, false)), result)
  }

  @Test fun `name search rejects invalid pagination before querying`() {
    val invalidPages = listOf(-1 to 20, 0 to 0, 0 to 101)

    val results = invalidPages.map { (offset, limit) -> service.findByNameSubstring("ab", offset, limit, false) }

    results.forEach { assertEquals(ErrorType.VALIDATION, assertIs<ErrorResult>(it).type) }
    verifyNoInteractions(repository, events)
  }
}
