package entity

import org.mockito.Answers
import org.mockito.Mockito.mockStatic
import org.mockito.kotlin.mock
import java.time.LocalDate
import kotlin.test.*

class RouteEntityTest {
  private val date = LocalDate.of(2026, 10, 20)
  private fun route() = RouteEntity(
    name = "Route", coordinates = mock<CoordinatesEntity>(),
    from = mock<LocationEntity>(), to = mock<LocationEntity>(),
    distance = null, rating = 1.0, creationDate = date
  )

  @Test fun `empty name is rejected`() {
    val entity = route().apply { name = "" }

    val error = assertFailsWith<IllegalArgumentException> { entity.validate() }

    assertEquals("Route.name must not be empty", error.message)
  }

  @Test fun `missing creation date is rejected`() {
    val entity = route().apply { creationDate = null }

    val error = assertFailsWith<IllegalArgumentException> { entity.validate() }

    assertEquals("Route.creationDate must not be null", error.message)
  }

  @Test fun `null distance is valid`() {
    val entity = route().apply { distance = null }

    val result = runCatching { entity.validate() }

    assertTrue(result.isSuccess)
  }

  @Test fun `distance above one is valid`() {
    val entity = route().apply { distance = Math.nextUp(1.0) }

    val result = runCatching { entity.validate() }

    assertTrue(result.isSuccess)
  }

  @Test fun `distance at the boundary is rejected`() {
    val entity = route().apply { distance = 1.0 }

    val error = assertFailsWith<IllegalArgumentException> { entity.validate() }

    assertEquals("Route.distance must be null or greater than 1", error.message)
  }

  @Test fun `nonpositive rating is rejected`() {
    val entity = route().apply { rating = 0.0 }

    val error = assertFailsWith<IllegalArgumentException> { entity.validate() }

    assertEquals("Route.rating must be greater than 0", error.message)
  }

  @Test fun `new route may have no generated id yet`() {
    val entity = route().apply { id = null }

    val result = runCatching { entity.validate() }

    assertTrue(result.isSuccess)
  }

  @Test fun `positive generated id is valid`() {
    val entity = route().apply { id = 1 }

    val result = runCatching { entity.validate() }

    assertTrue(result.isSuccess)
  }

  @Test fun `nonpositive id is rejected`() {
    val entity = route().apply { id = 0 }

    val error = assertFailsWith<IllegalArgumentException> { entity.validate() }

    assertEquals("Route.id must be greater than 0", error.message)
  }

  @Test fun `creation date is generated from the current date and overwrites input`() {
    val entity = route().apply { creationDate = LocalDate.of(2000, 1, 1) }
    mockStatic(LocalDate::class.java, Answers.CALLS_REAL_METHODS).use { clock ->
      clock.`when`<LocalDate> { LocalDate.now() }.thenReturn(date)

      entity.generateCreationDate()

      assertEquals(date, entity.creationDate)
    }
  }

  @Test fun `creation still validates required fields`() {
    val entity = route().apply { name = "" }
    mockStatic(LocalDate::class.java, Answers.CALLS_REAL_METHODS).use { clock ->
      clock.`when`<LocalDate> { LocalDate.now() }.thenReturn(date)

      val error = assertFailsWith<IllegalArgumentException> { entity.generateCreationDate() }

      assertEquals("Route.name must not be empty", error.message)
      assertEquals(date, entity.creationDate)
    }
  }

  @Test fun `JPA can construct and populate the route without constructor arguments`() {
    val constructor = RouteEntity::class.java.getDeclaredConstructor()
    val coordinates = mock<CoordinatesEntity>()
    val from = mock<LocationEntity>()
    val to = mock<LocationEntity>()

    val entity = constructor.newInstance().apply {
      id = 7
      name = "Route"
      this.coordinates = coordinates
      creationDate = date
      this.from = from
      this.to = to
      distance = 42.5
      rating = 8.5
    }
    val validation = runCatching { entity.validate() }

    assertEquals(7, entity.id)
    assertEquals("Route", entity.name)
    assertSame(coordinates, entity.coordinates)
    assertEquals(date, entity.creationDate)
    assertSame(from, entity.from)
    assertSame(to, entity.to)
    assertEquals(42.5, entity.distance)
    assertEquals(8.5, entity.rating)
    assertTrue(validation.isSuccess)
  }
}
