package entity

import kotlin.test.*

class LocationEntityTest {
  @Test fun `JPA can construct and populate a location without constructor arguments`() {
    val constructor = LocationEntity::class.java.getDeclaredConstructor()

    val entity = constructor.newInstance().apply {
      id = 7L
      x = Long.MIN_VALUE
      y = 2.5f
      z = Long.MAX_VALUE
      name = "Location"
    }

    assertEquals(7L, entity.id)
    assertEquals(Long.MIN_VALUE, entity.x)
    assertEquals(2.5f, entity.y)
    assertEquals(Long.MAX_VALUE, entity.z)
    assertEquals("Location", entity.name)
  }

  @Test fun `location name can be cleared during an update`() {
    val entity = LocationEntity(id = 7, x = 1, y = 2f, z = 3, name = "Location")

    entity.name = null

    assertNull(entity.name)
  }
}
