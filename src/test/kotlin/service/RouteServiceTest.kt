package service

import domain.ErrorType
import domain.ErrorResult
import domain.SuccessResult
import dto.Page

import dto.RouteDto
import domain.Coordinates
import domain.Location
import domain.Route
import entity.CoordinatesEntity
import entity.LocationEntity
import entity.RouteEntity
import jakarta.persistence.EntityNotFoundException
import org.mockito.kotlin.*
import org.springframework.context.ApplicationEventPublisher
import repository.*
import java.time.LocalDate
import kotlin.test.*

class RouteServiceTest {
  private val repository = mock<RouteRepository>()
  private val coordinates = mock<CoordinatesRepository>()
  private val locations = mock<LocationRepository>()
  private val events = mock<ApplicationEventPublisher>()
  private val service = RouteService(repository, coordinates, locations, events)
  private val data = RouteDto("Route", 1, 2, 3, null, 1.0)
  private val point = mock<CoordinatesEntity> {
    on { id } doReturn 1L
    on { x } doReturn 1.5
    on { y } doReturn 2.5
  }
  private val location = mock<LocationEntity> {
    on { id } doReturn 2L
    on { x } doReturn Long.MAX_VALUE
    on { y } doReturn 3.5f
    on { z } doReturn 4L
    on { name } doReturn null
  }
  private val destination = mock<LocationEntity> {
    on { id } doReturn 3L
    on { x } doReturn 5L
    on { y } doReturn 6.5f
    on { z } doReturn 7L
    on { name } doReturn "Destination"
  }
  private val creationDate = LocalDate.of(2026, 10, 6)

  private fun validRelations() {
    whenever(coordinates.findById(1)).thenReturn(point)
    whenever(locations.findById(2)).thenReturn(location)
    whenever(locations.findById(3)).thenReturn(destination)
  }

  private fun route(id: Int) = mock<RouteEntity>().also {
    whenever(it.id).thenReturn(id)
    whenever(it.name).thenReturn("Route $id")
    whenever(it.coordinates).thenReturn(point)
    whenever(it.creationDate).thenReturn(creationDate)
    whenever(it.from).thenReturn(location)
    whenever(it.to).thenReturn(destination)
    whenever(it.distance).thenReturn(null)
    whenever(it.rating).thenReturn(8.5)
  }

  private fun expectedRoute(id: Int) = Route(
    id, "Route $id", Coordinates(1, 1.5, 2.5), creationDate,
    Location(2, Long.MAX_VALUE, 3.5f, 4, null), Location(3, 5, 6.5f, 7, "Destination"), null, 8.5
  )

  @Test fun `find maps the complete route`() {
    val entity = route(7)
    whenever(entity.distance).thenReturn(42.5)
    whenever(repository.findById(7)).thenReturn(entity)

    val result = service.findById(7)

    assertEquals(SuccessResult(expectedRoute(7).copy(distance = 42.5)), result)
    verifyNoInteractions(events)
  }

  @Test fun `missing route returns a typed not found result`() {
    val id = 99

    val result = service.findById(id)

    assertEquals(ErrorResult(listOf("Route with id=99 not found"), ErrorType.NOT_FOUND), result)
  }

  @Test fun `invalid fields return all messages before looking up relations`() {
    val invalid = data.copy(name = "", distance = 1.0, rating = 0.0)

    val result = service.create(invalid)

    assertEquals(ErrorResult(listOf("Name must contain 1 to 255 characters", "Distance must be greater than 1 or empty", "Rating must be greater than 0"), ErrorType.VALIDATION), result)
    verifyNoInteractions(repository, coordinates, locations, events)
  }

  @Test fun `update rejects invalid fields before any write`() {
    val invalid = data.copy(name = "a".repeat(256), distance = Double.NaN, rating = Double.NaN)

    val result = service.update(7, invalid)

    assertEquals(ErrorResult(listOf("Name must contain 1 to 255 characters", "Distance must be greater than 1 or empty", "Rating must be greater than 0"), ErrorType.VALIDATION), result)
    verifyNoInteractions(repository, coordinates, locations, events)
  }

  @Test fun `maximum name length and distance above one are accepted`() {
    validRelations()
    val valid = data.copy(name = "a".repeat(255), distance = Math.nextUp(1.0))
    whenever(repository.create(valid)).thenReturn(7L)

    val result = service.create(valid)

    assertEquals(SuccessResult(7L), result)
    verify(repository).create(valid)
  }

  @Test fun `whitespace name is preserved`() {
    validRelations()
    val valid = data.copy(name = " ")
    whenever(repository.create(valid)).thenReturn(7L)

    val result = service.create(valid)

    assertEquals(SuccessResult(7L), result)
    verify(repository).create(valid)
  }

  @Test fun `missing coordinates prevent writes and location lookups`() {
    val expected = ErrorResult(listOf("Coordinates with id=1 not found"), ErrorType.VALIDATION)

    val result = service.create(data)

    assertEquals(expected, result)
    verifyNoInteractions(repository, locations, events)
  }

  @Test fun `both missing locations are reported`() {
    whenever(coordinates.findById(1)).thenReturn(point)

    val result = service.create(data)

    assertEquals(ErrorResult(listOf("Location with id=2 not found", "Location with id=3 not found"), ErrorType.VALIDATION), result)
    verifyNoInteractions(repository, events)
  }

  @Test fun `missing origin is reported when destination exists`() {
    whenever(locations.findById(3)).thenReturn(destination)

    val result = service.findExtreme(2, 3, true)

    assertEquals(ErrorResult(listOf("Location with id=2 not found"), ErrorType.VALIDATION), result)
    verifyNoInteractions(repository, events)
  }

  @Test fun `missing destination is reported when origin exists`() {
    whenever(locations.findById(2)).thenReturn(location)

    val result = service.findBetween(2, 3, RouteSortField.DISTANCE, 0, 20)

    assertEquals(ErrorResult(listOf("Location with id=3 not found"), ErrorType.VALIDATION), result)
    verifyNoInteractions(repository, events)
  }

  @Test fun `create returns the id and publishes after writing`() {
    validRelations()
    whenever(repository.create(data)).thenReturn(7L)

    val result = service.create(data)

    assertEquals(SuccessResult(7L), result)
    inOrder(repository, events) {
      verify(repository).create(data)
      verify(events).publishEvent(DataChanged)
    }
  }

  @Test fun `failed create propagates without publishing`() {
    validRelations()
    val failure = EntityNotFoundException("Missing route")
    whenever(repository.create(data)).thenThrow(failure)

    val error = assertFailsWith<EntityNotFoundException> { service.create(data) }

    assertSame(failure, error)
    verifyNoInteractions(events)
  }

  @Test fun `update returns the id and publishes after writing`() {
    validRelations()
    whenever(repository.update(7, data)).thenReturn(7L)

    val result = service.update(7, data)

    assertEquals(SuccessResult(7L), result)
    inOrder(repository, events) {
      verify(repository).update(7, data)
      verify(events).publishEvent(DataChanged)
    }
  }

  @Test fun `failed update propagates without publishing`() {
    validRelations()
    val failure = EntityNotFoundException("Missing route")
    whenever(repository.update(7, data)).thenThrow(failure)

    val error = assertFailsWith<EntityNotFoundException> { service.update(7, data) }

    assertSame(failure, error)
    verifyNoInteractions(events)
  }

  @Test fun `delete returns the id and publishes after writing`() {

    whenever(repository.deleteById(7)).thenReturn(7L)

    val result = service.delete(7)

    assertEquals(SuccessResult(7L), result)
    inOrder(repository, events) {
      verify(repository).deleteById(7)
      verify(events).publishEvent(DataChanged)
    }
  }

  @Test fun `failed delete propagates without publishing`() {

    val failure = EntityNotFoundException("Missing route")
    whenever(repository.deleteById(7)).thenThrow(failure)

    val error = assertFailsWith<EntityNotFoundException> { service.delete(7) }

    assertSame(failure, error)
    verifyNoInteractions(events)
  }

  @Test fun `delete by rating returns the id and publishes after writing`() {

    whenever(repository.deleteOneByRating(5.0)).thenReturn(7L)

    val result = service.deleteOneByRating(5.0)

    assertEquals(SuccessResult(7L), result)
    inOrder(repository, events) {
      verify(repository).deleteOneByRating(5.0)
      verify(events).publishEvent(DataChanged)
    }
  }

  @Test fun `failed delete by rating propagates without publishing`() {

    val failure = EntityNotFoundException("Missing route")
    whenever(repository.deleteOneByRating(5.0)).thenThrow(failure)

    val error = assertFailsWith<EntityNotFoundException> { service.deleteOneByRating(5.0) }

    assertSame(failure, error)
    verifyNoInteractions(events)
  }

  @Test fun `invalid pagination is rejected before every paginated query`() {
    val invalidPages = listOf(-1 to 20, 0 to 0, 0 to 101)
    val filter = RouteFilter("", "", "")

    val results = invalidPages.flatMap { (offset, limit) -> listOf(
      service.findAll(offset, limit),
      service.search(filter, RouteTableSort.ID, false, offset, limit),
      service.findByName("ab", offset, limit),
      service.findByRating(5.0, offset, limit),
      service.findBetween(2, 3, RouteSortField.DISTANCE, offset, limit)
    ) }

    results.forEach { assertEquals(ErrorType.VALIDATION, assertIs<ErrorResult>(it).type) }
    verifyNoInteractions(repository, coordinates, locations, events)
  }

  @Test fun `list returns a page with hidden lookahead`() {

    val items = listOf(route(11), route(12), route(13))
    whenever(repository.findAll(10, 3)).thenReturn(items)

    val result = service.findAll(10, 2)

    assertEquals(SuccessResult(Page(listOf(expectedRoute(11), expectedRoute(12)), 10, 2, true)), result)
    verify(repository).findAll(10, 3)
    verifyNoMoreInteractions(repository)
  }

  @Test fun `list returns a final page without lookahead`() {

    val items = listOf(route(11))
    whenever(repository.findAll(10, 3)).thenReturn(items)

    val result = service.findAll(10, 2)

    assertEquals(SuccessResult(Page(listOf(expectedRoute(11)), 10, 2, false)), result)
    verify(repository).findAll(10, 3)
    verifyNoMoreInteractions(repository)
  }

  @Test fun `table search returns a page with hidden lookahead`() {
    val filter = RouteFilter("%_", "from", "to")
    val items = listOf(route(11), route(12), route(13))
    whenever(repository.search(filter, RouteTableSort.TO_NAME, true, 10, 3)).thenReturn(items)

    val result = service.search(filter, RouteTableSort.TO_NAME, true, 10, 2)

    assertEquals(SuccessResult(Page(listOf(expectedRoute(11), expectedRoute(12)), 10, 2, true)), result)
    verify(repository).search(filter, RouteTableSort.TO_NAME, true, 10, 3)
    verifyNoMoreInteractions(repository)
  }

  @Test fun `table search returns a final page without lookahead`() {
    val filter = RouteFilter("%_", "from", "to")
    val items = listOf(route(11))
    whenever(repository.search(filter, RouteTableSort.TO_NAME, true, 10, 3)).thenReturn(items)

    val result = service.search(filter, RouteTableSort.TO_NAME, true, 10, 2)

    assertEquals(SuccessResult(Page(listOf(expectedRoute(11)), 10, 2, false)), result)
    verify(repository).search(filter, RouteTableSort.TO_NAME, true, 10, 3)
    verifyNoMoreInteractions(repository)
  }

  @Test fun `name operation returns a page with hidden lookahead`() {

    val items = listOf(route(11), route(12), route(13))
    whenever(repository.findByNameSubstring("%_", 10, 3)).thenReturn(items)

    val result = service.findByName("%_", 10, 2)

    assertEquals(SuccessResult(Page(listOf(expectedRoute(11), expectedRoute(12)), 10, 2, true)), result)
    verify(repository).findByNameSubstring("%_", 10, 3)
    verifyNoMoreInteractions(repository)
  }

  @Test fun `name operation returns a final page without lookahead`() {

    val items = listOf(route(11))
    whenever(repository.findByNameSubstring("%_", 10, 3)).thenReturn(items)

    val result = service.findByName("%_", 10, 2)

    assertEquals(SuccessResult(Page(listOf(expectedRoute(11)), 10, 2, false)), result)
    verify(repository).findByNameSubstring("%_", 10, 3)
    verifyNoMoreInteractions(repository)
  }

  @Test fun `rating operation returns a page with hidden lookahead`() {

    val items = listOf(route(11), route(12), route(13))
    whenever(repository.findByRatingGreaterThan(5.0, 10, 3)).thenReturn(items)

    val result = service.findByRating(5.0, 10, 2)

    assertEquals(SuccessResult(Page(listOf(expectedRoute(11), expectedRoute(12)), 10, 2, true)), result)
    verify(repository).findByRatingGreaterThan(5.0, 10, 3)
    verifyNoMoreInteractions(repository)
  }

  @Test fun `rating operation returns a final page without lookahead`() {

    val items = listOf(route(11))
    whenever(repository.findByRatingGreaterThan(5.0, 10, 3)).thenReturn(items)

    val result = service.findByRating(5.0, 10, 2)

    assertEquals(SuccessResult(Page(listOf(expectedRoute(11)), 10, 2, false)), result)
    verify(repository).findByRatingGreaterThan(5.0, 10, 3)
    verifyNoMoreInteractions(repository)
  }

  @Test fun `sorted operation returns a page with hidden lookahead`() {
    validRelations()
    val items = listOf(route(11), route(12), route(13))
    whenever(repository.findBetweenLocationsSorted(2, 3, RouteSortField.DISTANCE, 10, 3)).thenReturn(items)

    val result = service.findBetween(2, 3, RouteSortField.DISTANCE, 10, 2)

    assertEquals(SuccessResult(Page(listOf(expectedRoute(11), expectedRoute(12)), 10, 2, true)), result)
    verify(repository).findBetweenLocationsSorted(2, 3, RouteSortField.DISTANCE, 10, 3)
    verifyNoMoreInteractions(repository)
  }

  @Test fun `sorted operation returns a final page without lookahead`() {
    validRelations()
    val items = listOf(route(11))
    whenever(repository.findBetweenLocationsSorted(2, 3, RouteSortField.DISTANCE, 10, 3)).thenReturn(items)

    val result = service.findBetween(2, 3, RouteSortField.DISTANCE, 10, 2)

    assertEquals(SuccessResult(Page(listOf(expectedRoute(11)), 10, 2, false)), result)
    verify(repository).findBetweenLocationsSorted(2, 3, RouteSortField.DISTANCE, 10, 3)
    verifyNoMoreInteractions(repository)
  }

  @Test fun `extreme operation returns the matching route`() {
    validRelations()
    val matching = route(7)
    whenever(repository.findExtremeBetweenLocations(2, 3, false)).thenReturn(matching)

    val result = service.findExtreme(2, 3, false)

    assertEquals(SuccessResult(expectedRoute(7)), result)
    verify(repository).findExtremeBetweenLocations(2, 3, false)
  }

  @Test fun `extreme operation returns success with null when no route matches`() {
    validRelations()
    whenever(repository.findExtremeBetweenLocations(2, 3, true)).thenReturn(null)

    val result = service.findExtreme(2, 3, true)

    assertEquals(SuccessResult<Route?>(null), result)
    verify(repository).findExtremeBetweenLocations(2, 3, true)
  }
}
