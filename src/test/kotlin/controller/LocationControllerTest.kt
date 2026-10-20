package controller

import domain.Location
import domain.SuccessResult
import domain.ErrorResult
import domain.ErrorType
import dto.LocationDto
import dto.Page
import org.mockito.kotlin.*
import org.springframework.web.server.ResponseStatusException
import service.LocationService
import kotlin.test.*

class LocationControllerTest {
  private val service = mock<LocationService>()
  private val controller = LocationController(service)
  private val data = LocationDto(1, 2f, 3, null)

  @Test fun `list delegates pagination and returns the unwrapped page`() {
    val page = Page(listOf(mock<Location>()), 10, 20, true)
    whenever(service.findAll(10, 20, true)).thenReturn(SuccessResult(page))

    val result = controller.findAll(10, 20, true)

    assertSame(page, result)
    verify(service).findAll(10, 20, true)
    verifyNoMoreInteractions(service)
  }

  @Test fun `find delegates id and returns the unwrapped domain object`() {
    val value = mock<Location>()
    whenever(service.findById(7)).thenReturn(SuccessResult(value))

    val result = controller.findById(7)

    assertSame(value, result)
    verify(service).findById(7)
  }

  @Test fun `name search delegates literal substring sort and pagination`() {
    val page = Page(listOf(mock<Location>()), 10, 20, true)
    whenever(service.findByNameSubstring("%_", 10, 20, true)).thenReturn(SuccessResult(page))

    val result = controller.findByNameSubstring("%_", 10, 20, true)

    assertSame(page, result)
    verify(service).findByNameSubstring("%_", 10, 20, true)
    verifyNoMoreInteractions(service)
  }

  @Test fun `create delegates arguments and returns the unwrapped id`() {
    whenever(service.create(data)).thenReturn(SuccessResult(7L))

    val result = controller.create(data)

    assertEquals(7L, result)
    verify(service).create(data)
  }

  @Test fun `update delegates arguments and returns the unwrapped id`() {
    whenever(service.update(7, data)).thenReturn(SuccessResult(7L))

    val result = controller.update(7, data)

    assertEquals(7L, result)
    verify(service).update(7, data)
  }

  @Test fun `delete delegates arguments and returns the unwrapped id`() {
    whenever(service.delete(7)).thenReturn(SuccessResult(7L))

    val result = controller.delete(7)

    assertEquals(7L, result)
    verify(service).delete(7)
  }

  @Test fun `missing object result becomes HTTP 404`() {
    whenever(service.findById(7)).thenReturn(ErrorResult(listOf("Object not found"), ErrorType.NOT_FOUND))

    val error = assertFailsWith<ResponseStatusException> { controller.findById(7) }

    assertEquals(404, error.statusCode.value())
    assertEquals("Object not found", error.reason)
  }

  @Test fun `invalid input becomes HTTP 400 with all messages`() {
    whenever(service.create(data)).thenReturn(ErrorResult(listOf("First error", "Second error"), ErrorType.VALIDATION))

    val error = assertFailsWith<ResponseStatusException> { controller.create(data) }

    assertEquals(400, error.statusCode.value())
    assertEquals("First error; Second error", error.reason)
  }

  @Test fun `unexpected service exception propagates to the global handler`() {
    val failure = IllegalStateException("Service failure")
    whenever(service.findById(7)).thenThrow(failure)

    val error = assertFailsWith<IllegalStateException> { controller.findById(7) }

    assertSame(failure, error)
  }
}
