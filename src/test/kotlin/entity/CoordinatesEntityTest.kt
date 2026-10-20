package entity

import kotlin.test.*

class CoordinatesEntityTest {
  @Test fun `x boundary is exclusive`() {
    val entity = CoordinatesEntity(x = -558.0, y = 0.0)

    val error = assertFailsWith<IllegalArgumentException> { entity.validate() }

    assertEquals("Coordinates.x must be greater than -558", error.message)
  }

  @Test fun `y boundary is exclusive`() {
    val entity = CoordinatesEntity(x = 0.0, y = -844.0)

    val error = assertFailsWith<IllegalArgumentException> { entity.validate() }

    assertEquals("Coordinates.y must be greater than -844", error.message)
  }

  @Test fun `values immediately above the bounds are valid`() {
    val entity = CoordinatesEntity(x = Math.nextUp(-558.0), y = Math.nextUp(-844.0))

    val result = runCatching { entity.validate() }

    assertTrue(result.isSuccess)
  }

  @Test fun `NaN fails coordinate validation`() {
    val entity = CoordinatesEntity(x = Double.NaN, y = 0.0)

    val error = assertFailsWith<IllegalArgumentException> { entity.validate() }

    assertEquals("Coordinates.x must be greater than -558", error.message)
  }

  @Test fun `JPA can construct and populate coordinates without constructor arguments`() {
    val constructor = CoordinatesEntity::class.java.getDeclaredConstructor()

    val entity = constructor.newInstance().apply { id = 7L; x = 1.5; y = 2.5 }
    val validation = runCatching { entity.validate() }

    assertEquals(7L, entity.id)
    assertEquals(1.5, entity.x)
    assertEquals(2.5, entity.y)
    assertTrue(validation.isSuccess)
  }
}
