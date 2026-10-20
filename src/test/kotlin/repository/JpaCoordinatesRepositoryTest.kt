package repository

import dto.CoordinatesDto
import entity.CoordinatesEntity
import jakarta.persistence.EntityManager
import jakarta.persistence.EntityNotFoundException
import jakarta.persistence.TypedQuery
import org.mockito.Answers
import org.mockito.kotlin.*
import kotlin.test.*

class JpaCoordinatesRepositoryTest {
  private val manager = mock<EntityManager>()
  private val repository = JpaCoordinatesRepository(manager)
  private val data = CoordinatesDto(1.5, 2.5)

  @Test fun `create persists DTO fields and returns the generated id`() {
    val generatedId = Int.MAX_VALUE.toLong() + 10
    val entity = argumentCaptor<CoordinatesEntity>()
    doAnswer { invocation -> (invocation.arguments[0] as CoordinatesEntity).id = generatedId; null }
      .whenever(manager).persist(any())

    val result = repository.create(data)

    assertEquals(generatedId, result)
    inOrder(manager) {
      verify(manager).persist(entity.capture())
      verify(manager).flush()
    }
    assertEquals(data.x, entity.firstValue.x)
    assertEquals(data.y, entity.firstValue.y)
  }

  @Test fun `missing generated id fails instead of returning an invalid value`() {
    val invalidPersistence = data

    val error = assertFailsWith<NullPointerException> { repository.create(invalidPersistence) }

    assertIs<NullPointerException>(error)
    verify(manager).flush()
  }

  @Test fun `find returns the managed entity`() {
    val entity = mock<CoordinatesEntity>()
    whenever(manager.find(CoordinatesEntity::class.java, 7L)).thenReturn(entity)

    val result = repository.findById(7)

    assertSame(entity, result)
    verify(manager).find(CoordinatesEntity::class.java, 7L)
  }

  @Test fun `find returns null for a missing object`() {
    val id = 7L

    val result = repository.findById(id)

    assertNull(result)
  }

  @Test fun `update assigns all managed fields without merge`() {
    val entity = mock<CoordinatesEntity>()
    whenever(manager.find(CoordinatesEntity::class.java, 7L)).thenReturn(entity)

    val result = repository.update(7, data)

    assertEquals(7L, result)
    verify(entity).x = data.x
    verify(entity).y = data.y
    verify(entity, never()).id = any()
    verify(manager, never()).merge(any<CoordinatesEntity>())
  }

  @Test fun `update fails before modifying a missing object`() {
    val id = 7L

    val error = assertFailsWith<EntityNotFoundException> { repository.update(id, data) }

    assertEquals("Coordinates with id=7 not found", error.message)
    verify(manager, never()).merge(any<CoordinatesEntity>())
  }

  @Test fun `delete removes the managed entity and returns its id`() {
    val entity = mock<CoordinatesEntity>()
    whenever(manager.find(CoordinatesEntity::class.java, 7L)).thenReturn(entity)

    val result = repository.deleteById(7)

    assertEquals(7L, result)
    verify(manager).remove(entity)
    verifyNoInteractions(entity)
  }

  @Test fun `delete fails without removing anything when object is missing`() {
    val id = 7L

    val error = assertFailsWith<EntityNotFoundException> { repository.deleteById(id) }

    assertEquals("Coordinates with id=7 not found", error.message)
    verify(manager, never()).remove(any())
  }

  @Test fun `list uses stable id ordering and delegates pagination`() {
    val query = mock<TypedQuery<CoordinatesEntity>>(defaultAnswer = Answers.RETURNS_SELF)
    val items = listOf(mock<CoordinatesEntity>())
    whenever(manager.createQuery(any<String>(), eq(CoordinatesEntity::class.java))).thenReturn(query)
    whenever(query.resultList).thenReturn(items)

    val result = repository.findAll(20, 10)

    assertSame(items, result)
    verify(manager).createQuery("SELECT c FROM CoordinatesEntity c ORDER BY c.id", CoordinatesEntity::class.java)
    verify(query).setFirstResult(20)
    verify(query).setMaxResults(10)
  }
}
