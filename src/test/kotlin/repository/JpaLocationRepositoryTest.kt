package repository

import dto.LocationDto
import entity.LocationEntity
import jakarta.persistence.EntityManager
import jakarta.persistence.EntityNotFoundException
import jakarta.persistence.TypedQuery
import org.mockito.Answers
import org.mockito.kotlin.*
import kotlin.test.*

class JpaLocationRepositoryTest {
  private val manager = mock<EntityManager>()
  private val repository = JpaLocationRepository(manager)
  private val data = LocationDto(Long.MIN_VALUE, 2.5f, Long.MAX_VALUE, null)

  @Test fun `create persists DTO fields and returns the generated id`() {
    val generatedId = Int.MAX_VALUE.toLong() + 10
    val entity = argumentCaptor<LocationEntity>()
    doAnswer { invocation -> (invocation.arguments[0] as LocationEntity).id = generatedId; null }
      .whenever(manager).persist(any())

    val result = repository.create(data)

    assertEquals(generatedId, result)
    inOrder(manager) {
      verify(manager).persist(entity.capture())
      verify(manager).flush()
    }
    assertEquals(data.x, entity.firstValue.x)
    assertEquals(data.y, entity.firstValue.y)
    assertEquals(data.z, entity.firstValue.z)
    assertNull(entity.firstValue.name)
  }

  @Test fun `missing generated id fails instead of returning an invalid value`() {
    val invalidPersistence = data

    val error = assertFailsWith<IllegalStateException> { repository.create(invalidPersistence) }

    assertEquals("Location.id was not generated after persistence", error.message)
    verify(manager).flush()
  }

  @Test fun `find returns the managed entity`() {
    val entity = mock<LocationEntity>()
    whenever(manager.find(LocationEntity::class.java, 7L)).thenReturn(entity)

    val result = repository.findById(7)

    assertSame(entity, result)
    verify(manager).find(LocationEntity::class.java, 7L)
  }

  @Test fun `find returns null for a missing object`() {
    val id = 7L

    val result = repository.findById(id)

    assertNull(result)
  }

  @Test fun `update assigns all managed fields without merge`() {
    val entity = mock<LocationEntity>()
    whenever(manager.find(LocationEntity::class.java, 7L)).thenReturn(entity)

    val result = repository.update(7, data)

    assertEquals(7L, result)
    verify(entity).x = data.x
    verify(entity).y = data.y
    verify(entity).z = data.z
    verify(entity).name = null
    verify(entity, never()).id = any()
    verify(manager, never()).merge(any<LocationEntity>())
  }

  @Test fun `update fails before modifying a missing object`() {
    val id = 7L

    val error = assertFailsWith<EntityNotFoundException> { repository.update(id, data) }

    assertEquals("Location with id=7 not found", error.message)
    verify(manager, never()).merge(any<LocationEntity>())
  }

  @Test fun `delete removes the managed entity and returns its id`() {
    val entity = mock<LocationEntity>()
    whenever(manager.find(LocationEntity::class.java, 7L)).thenReturn(entity)

    val result = repository.deleteById(7)

    assertEquals(7L, result)
    verify(manager).remove(entity)
    verifyNoInteractions(entity)
  }

  @Test fun `delete fails without removing anything when object is missing`() {
    val id = 7L

    val error = assertFailsWith<EntityNotFoundException> { repository.deleteById(id) }

    assertEquals("Location with id=7 not found", error.message)
    verify(manager, never()).remove(any())
  }

  @Test fun `list uses ASC ordering and database pagination`() {
    val query = mock<TypedQuery<LocationEntity>>(defaultAnswer = Answers.RETURNS_SELF)
    val items = listOf(mock<LocationEntity>())
    whenever(manager.createQuery(any<String>(), eq(LocationEntity::class.java))).thenReturn(query)
    whenever(query.resultList).thenReturn(items)

    val result = repository.findAll(20, 10, false)

    assertSame(items, result)
    verify(manager).createQuery("SELECT l FROM LocationEntity l ORDER BY l.name ASC, l.id ASC", LocationEntity::class.java)
    verify(query).setFirstResult(20)
    verify(query).setMaxResults(10)
    verify(query, never()).setParameter(any<String>(), any())
  }

  @Test fun `list uses DESC ordering and database pagination`() {
    val query = mock<TypedQuery<LocationEntity>>(defaultAnswer = Answers.RETURNS_SELF)
    val items = listOf(mock<LocationEntity>())
    whenever(manager.createQuery(any<String>(), eq(LocationEntity::class.java))).thenReturn(query)
    whenever(query.resultList).thenReturn(items)

    val result = repository.findAll(20, 10, true)

    assertSame(items, result)
    verify(manager).createQuery("SELECT l FROM LocationEntity l ORDER BY l.name DESC, l.id ASC", LocationEntity::class.java)
    verify(query).setFirstResult(20)
    verify(query).setMaxResults(10)
    verify(query, never()).setParameter(any<String>(), any())
  }

  @Test fun `name search uses ASC ordering and database pagination`() {
    val query = mock<TypedQuery<LocationEntity>>(defaultAnswer = Answers.RETURNS_SELF)
    val items = listOf(mock<LocationEntity>())
    whenever(manager.createQuery(any<String>(), eq(LocationEntity::class.java))).thenReturn(query)
    whenever(query.resultList).thenReturn(items)

    val result = repository.findByNameSubstring("%_", 20, 10, false)

    assertSame(items, result)
    verify(manager).createQuery("SELECT l FROM LocationEntity l WHERE LOCATE(LOWER(:name), LOWER(COALESCE(l.name, ''))) > 0 ORDER BY l.name ASC, l.id ASC", LocationEntity::class.java)
    verify(query).setFirstResult(20)
    verify(query).setMaxResults(10)
    verify(query).setParameter("name", "%_")
  }

  @Test fun `name search uses DESC ordering and database pagination`() {
    val query = mock<TypedQuery<LocationEntity>>(defaultAnswer = Answers.RETURNS_SELF)
    val items = listOf(mock<LocationEntity>())
    whenever(manager.createQuery(any<String>(), eq(LocationEntity::class.java))).thenReturn(query)
    whenever(query.resultList).thenReturn(items)

    val result = repository.findByNameSubstring("%_", 20, 10, true)

    assertSame(items, result)
    verify(manager).createQuery("SELECT l FROM LocationEntity l WHERE LOCATE(LOWER(:name), LOWER(COALESCE(l.name, ''))) > 0 ORDER BY l.name DESC, l.id ASC", LocationEntity::class.java)
    verify(query).setFirstResult(20)
    verify(query).setMaxResults(10)
    verify(query).setParameter("name", "%_")
  }

  @Test fun `omitted sort argument uses ascending ordering`() {
    val query = mock<TypedQuery<LocationEntity>>(defaultAnswer = Answers.RETURNS_SELF)
    val items = emptyList<LocationEntity>()
    whenever(manager.createQuery(any<String>(), eq(LocationEntity::class.java))).thenReturn(query)
    whenever(query.resultList).thenReturn(items)
    val contract: LocationRepository = repository

    val result = contract.findAll(0, 20)

    assertSame(items, result)
    verify(manager).createQuery("SELECT l FROM LocationEntity l ORDER BY l.name ASC, l.id ASC", LocationEntity::class.java)
  }
}
