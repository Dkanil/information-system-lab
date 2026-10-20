package controller

import domain.Route
import domain.SuccessResult
import dto.Page
import org.mockito.kotlin.*
import repository.RouteSortField
import service.RouteService
import kotlin.test.*

class OperationControllerTest {
  private val service = mock<RouteService>()
  private val controller = OperationController(service)

  @Test fun `delete by rating delegates and unwraps the id`() {
    whenever(service.deleteOneByRating(5.0)).thenReturn(SuccessResult(7L))

    val result = controller.deleteOneByRating(5.0)

    assertEquals(7L, result)
    verify(service).deleteOneByRating(5.0)
  }

  @Test fun `name operation delegates substring and pagination`() {
    val page = Page(listOf(mock<Route>()), 10, 20, false)
    whenever(service.findByName("%_", 10, 20)).thenReturn(SuccessResult(page))

    val result = controller.findByName("%_", 10, 20)

    assertSame(page, result)
    verify(service).findByName("%_", 10, 20)
  }

  @Test fun `rating operation delegates threshold and pagination`() {
    val page = Page(listOf(mock<Route>()), 10, 20, false)
    whenever(service.findByRating(5.0, 10, 20)).thenReturn(SuccessResult(page))

    val result = controller.findByRating(5.0, 10, 20)

    assertSame(page, result)
    verify(service).findByRating(5.0, 10, 20)
  }

  @Test fun `extreme operation delegates locations and direction`() {
    val route = mock<Route>()
    whenever(service.findExtreme(1, 2, false)).thenReturn(SuccessResult(route))

    val result = controller.findExtreme(1, 2, false)

    assertSame(route, result)
    verify(service).findExtreme(1, 2, false)
  }

  @Test fun `extreme operation preserves a successful empty result`() {
    whenever(service.findExtreme(1, 2, true)).thenReturn(SuccessResult(null))

    val result = controller.findExtreme(1, 2, true)

    assertNull(result)
    verify(service).findExtreme(1, 2, true)
  }

  @Test fun `between operation delegates all arguments`() {
    val page = Page(listOf(mock<Route>()), 10, 20, false)
    whenever(service.findBetween(1, 2, RouteSortField.DISTANCE, 10, 20)).thenReturn(SuccessResult(page))

    val result = controller.findBetween(1, 2, RouteSortField.DISTANCE, 10, 20)

    assertSame(page, result)
    verify(service).findBetween(1, 2, RouteSortField.DISTANCE, 10, 20)
  }
}
