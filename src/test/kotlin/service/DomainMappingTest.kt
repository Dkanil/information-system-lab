package service

import domain.Coordinates
import domain.Location
import domain.Route
import entity.CoordinatesEntity
import entity.LocationEntity
import entity.RouteEntity
import org.mockito.kotlin.*
import java.time.LocalDate
import kotlin.test.*

class DomainMappingTest {
  private val coordinates = mock<CoordinatesEntity> {
    on { id } doReturn 1L
    on { x } doReturn 2.5
    on { y } doReturn 3.5
  }
  private val from = mock<LocationEntity> {
    on { id } doReturn 4L
    on { x } doReturn Long.MIN_VALUE
    on { y } doReturn 5.5f
    on { z } doReturn Long.MAX_VALUE
    on { name } doReturn null
  }
  private val to = mock<LocationEntity> {
    on { id } doReturn 6L
    on { x } doReturn 7L
    on { y } doReturn 8.5f
    on { z } doReturn 9L
    on { name } doReturn "Destination"
  }
  private val date = LocalDate.of(2026, 10, 20)
  private val route = mock<RouteEntity> {
    on { id } doReturn 10
    on { name } doReturn "Route"
    on { coordinates } doReturn coordinates
    on { creationDate } doReturn date
    on { from } doReturn from
    on { to } doReturn to
    on { distance } doReturn 12.5
    on { rating } doReturn 13.5
  }

  @Test fun `coordinates mapping preserves all values`() {
    val expected = Coordinates(1, 2.5, 3.5)

    val result = coordinates.toDomain()

    assertEquals(expected, result)
  }

  @Test fun `coordinates mapping rejects a missing generated id`() {
    whenever(coordinates.id).thenReturn(null)

    val error = assertFailsWith<IllegalStateException> { coordinates.toDomain() }

    assertEquals("Persisted coordinates have no id", error.message)
  }

  @Test fun `location mapping preserves long precision and nullable name`() {
    val expected = Location(4, Long.MIN_VALUE, 5.5f, Long.MAX_VALUE, null)

    val result = from.toDomain()

    assertEquals(expected, result)
  }

  @Test fun `location mapping rejects a missing generated id`() {
    whenever(from.id).thenReturn(null)

    val error = assertFailsWith<IllegalStateException> { from.toDomain() }

    assertEquals("Persisted location has no id", error.message)
  }

  @Test fun `route mapping includes all fields and complete related objects`() {
    val expected = Route(10, "Route", Coordinates(1, 2.5, 3.5), date,
      Location(4, Long.MIN_VALUE, 5.5f, Long.MAX_VALUE, null), Location(6, 7, 8.5f, 9, "Destination"), 12.5, 13.5)

    val result = route.toDomain()

    assertEquals(expected, result)
  }

  @Test fun `route mapping preserves nullable distance`() {
    whenever(route.distance).thenReturn(null)

    val result = route.toDomain()

    assertNull(result.distance)
  }

  @Test fun `route mapping rejects a missing generated id`() {
    whenever(route.id).thenReturn(null)

    val error = assertFailsWith<IllegalStateException> { route.toDomain() }

    assertEquals("Persisted route has no id", error.message)
  }

  @Test fun `route mapping rejects a missing creation date`() {
    whenever(route.creationDate).thenReturn(null)

    val error = assertFailsWith<IllegalStateException> { route.toDomain() }

    assertEquals("Persisted route has no creation date", error.message)
  }
}
