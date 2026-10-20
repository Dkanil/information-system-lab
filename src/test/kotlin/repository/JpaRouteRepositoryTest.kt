package repository

import dto.RouteDto
import entity.CoordinatesEntity
import entity.LocationEntity
import entity.RouteEntity
import jakarta.persistence.EntityManager
import jakarta.persistence.EntityNotFoundException
import jakarta.persistence.Query
import jakarta.persistence.TypedQuery
import org.mockito.Answers
import org.mockito.kotlin.*
import kotlin.test.*

class JpaRouteRepositoryTest {
  private val manager = mock<EntityManager>()
  private val repository = JpaRouteRepository(manager)
  private val point = mock<CoordinatesEntity>()
  private val from = mock<LocationEntity>()
  private val to = mock<LocationEntity>()
  private val data = RouteDto("Route", 1, 2, 3, null, 1.0)

  private fun relations() {
    whenever(manager.find(CoordinatesEntity::class.java, 1L)).thenReturn(point)
    whenever(manager.find(LocationEntity::class.java, 2L)).thenReturn(from)
    whenever(manager.find(LocationEntity::class.java, 3L)).thenReturn(to)
  }

  @Test fun `create persists DTO fields and reuses existing related entities`() {
    relations()
    val entity = argumentCaptor<RouteEntity>()
    doAnswer { invocation -> (invocation.arguments[0] as RouteEntity).id = 7; null }.whenever(manager).persist(any())

    val result = repository.create(data)

    assertEquals(7L, result)
    inOrder(manager) {
      verify(manager).find(CoordinatesEntity::class.java, 1L)
      verify(manager).find(LocationEntity::class.java, 2L)
      verify(manager).find(LocationEntity::class.java, 3L)
      verify(manager).persist(entity.capture())
      verify(manager).flush()
    }
    assertEquals(data.name, entity.firstValue.name)
    assertSame(point, entity.firstValue.coordinates)
    assertSame(from, entity.firstValue.from)
    assertSame(to, entity.firstValue.to)
    assertNull(entity.firstValue.distance)
    assertEquals(data.rating, entity.firstValue.rating)
  }

  @Test fun `create fails when coordinates are missing`() {
    val expected = "Coordinates with id=1 not found"

    val error = assertFailsWith<EntityNotFoundException> { repository.create(data) }

    assertEquals(expected, error.message)
    verify(manager, never()).persist(any())
    verify(manager, never()).find(eq(LocationEntity::class.java), any())
  }

  @Test fun `create fails when origin is missing`() {
    whenever(manager.find(CoordinatesEntity::class.java, 1L)).thenReturn(point)

    val error = assertFailsWith<EntityNotFoundException> { repository.create(data) }

    assertEquals("Location with id=2 not found", error.message)
    verify(manager, never()).persist(any())
  }

  @Test fun `create fails when destination is missing`() {
    whenever(manager.find(CoordinatesEntity::class.java, 1L)).thenReturn(point)
    whenever(manager.find(LocationEntity::class.java, 2L)).thenReturn(from)

    val error = assertFailsWith<EntityNotFoundException> { repository.create(data) }

    assertEquals("Location with id=3 not found", error.message)
    verify(manager, never()).persist(any())
  }

  @Test fun `create fails when persistence does not assign an id`() {
    relations()

    val error = assertFailsWith<NullPointerException> { repository.create(data) }

    assertIs<NullPointerException>(error)
    verify(manager).flush()
  }

  @Test fun `update changes all managed fields without modifying generated values`() {
    relations()
    val route = mock<RouteEntity>()
    val updated = data.copy(distance = 42.5)
    whenever(manager.find(RouteEntity::class.java, 7)).thenReturn(route)

    val result = repository.update(7, updated)

    assertEquals(7L, result)
    verify(route).name = updated.name
    verify(route).coordinates = point
    verify(route).from = from
    verify(route).to = to
    verify(route).distance = 42.5
    verify(route).rating = updated.rating
    verify(route, never()).id = any()
    verify(route, never()).creationDate = any()
    verify(manager, never()).merge(any<RouteEntity>())
  }

  @Test fun `update resolves all relations before modifying managed fields`() {
    val route = mock<RouteEntity>()
    whenever(manager.find(RouteEntity::class.java, 7)).thenReturn(route)
    whenever(manager.find(CoordinatesEntity::class.java, 1L)).thenReturn(point)
    whenever(manager.find(LocationEntity::class.java, 2L)).thenReturn(from)

    val error = assertFailsWith<EntityNotFoundException> { repository.update(7, data) }

    assertEquals("Location with id=3 not found", error.message)
    verifyNoInteractions(route)
  }

  @Test fun `update fails if route is missing`() {
    val id = 7

    val error = assertFailsWith<EntityNotFoundException> { repository.update(id, data) }

    assertEquals("Route with id=7 not found", error.message)
    verify(manager, never()).merge(any<RouteEntity>())
  }

  @Test fun `delete removes only the route then flushes and clears`() {
    val route = mock<RouteEntity>()
    whenever(manager.find(RouteEntity::class.java, 7)).thenReturn(route)

    val result = repository.deleteById(7)

    assertEquals(7L, result)
    inOrder(manager) {
      verify(manager).find(RouteEntity::class.java, 7)
      verify(manager).remove(route)
      verify(manager).flush()
      verify(manager).clear()
    }
    verify(manager, times(1)).remove(any())
    verifyNoInteractions(route)
  }

  @Test fun `delete fails without removing anything if route is missing`() {
    val id = 7

    val error = assertFailsWith<EntityNotFoundException> { repository.deleteById(id) }

    assertEquals("Route with id=7 not found", error.message)
    verify(manager, never()).remove(any())
  }

  @Test fun `find returns the managed route`() {
    val route = mock<RouteEntity>()
    whenever(manager.find(RouteEntity::class.java, 7)).thenReturn(route)

    val result = repository.findById(7)

    assertSame(route, result)
  }

  @Test fun `find returns null for a missing route`() {
    val id = 7

    val result = repository.findById(id)

    assertNull(result)
  }

  @Test fun `list uses stable id ordering and database pagination`() {
    val query = mock<TypedQuery<RouteEntity>>(defaultAnswer = Answers.RETURNS_SELF)
    val routes = listOf(mock<RouteEntity>())
    whenever(manager.createQuery(any<String>(), eq(RouteEntity::class.java))).thenReturn(query)
    whenever(query.resultList).thenReturn(routes)

    val result = repository.findAll(20, 10)

    assertSame(routes, result)
    verify(manager).createQuery("SELECT r FROM RouteEntity r ORDER BY r.id", RouteEntity::class.java)
    verify(query).setFirstResult(20)
    verify(query).setMaxResults(10)
  }

  @Test fun `count returns the scalar query result`() {
    val query = mock<TypedQuery<Long>>()
    whenever(manager.createQuery("SELECT COUNT(r) FROM RouteEntity r", Long::class.javaObjectType)).thenReturn(query)
    whenever(query.singleResult).thenReturn(42L)

    val result = repository.count()

    assertEquals(42L, result)
  }

  @Test fun `table search binds filters and applies ASC ordering`() {
    val query = mock<TypedQuery<RouteEntity>>(defaultAnswer = Answers.RETURNS_SELF)
    val routes = listOf(mock<RouteEntity>())
    val sql = argumentCaptor<String>()
    whenever(manager.createQuery(any<String>(), eq(RouteEntity::class.java))).thenReturn(query)
    whenever(query.resultList).thenReturn(routes)

    val result = repository.search(RouteFilter("%_", "from", "to"), RouteTableSort.NAME, false, 20, 10)

    assertSame(routes, result)
    verify(manager).createQuery(sql.capture(), eq(RouteEntity::class.java))
    assertTrue(sql.firstValue.contains("ORDER BY r.name ASC, r.id ASC"))
    assertTrue(sql.firstValue.contains("LOCATE(LOWER(:name), LOWER(r.name)) > 0"))
    assertTrue(sql.firstValue.contains("LOCATE(LOWER(:fromName), LOWER(COALESCE(r.from.name, ''))) > 0"))
    assertTrue(sql.firstValue.contains("LOCATE(LOWER(:toName), LOWER(COALESCE(r.to.name, ''))) > 0"))
    verify(query).setParameter("name", "%_")
    verify(query).setParameter("fromName", "from")
    verify(query).setParameter("toName", "to")
    verify(query).setFirstResult(20)
    verify(query).setMaxResults(10)
  }

  @Test fun `table search binds filters and applies DESC ordering`() {
    val query = mock<TypedQuery<RouteEntity>>(defaultAnswer = Answers.RETURNS_SELF)
    val routes = listOf(mock<RouteEntity>())
    val sql = argumentCaptor<String>()
    whenever(manager.createQuery(any<String>(), eq(RouteEntity::class.java))).thenReturn(query)
    whenever(query.resultList).thenReturn(routes)

    val result = repository.search(RouteFilter("%_", "from", "to"), RouteTableSort.NAME, true, 20, 10)

    assertSame(routes, result)
    verify(manager).createQuery(sql.capture(), eq(RouteEntity::class.java))
    assertTrue(sql.firstValue.contains("ORDER BY r.name DESC, r.id ASC"))
    assertTrue(sql.firstValue.contains("LOCATE(LOWER(:name), LOWER(r.name)) > 0"))
    assertTrue(sql.firstValue.contains("LOCATE(LOWER(:fromName), LOWER(COALESCE(r.from.name, ''))) > 0"))
    assertTrue(sql.firstValue.contains("LOCATE(LOWER(:toName), LOWER(COALESCE(r.to.name, ''))) > 0"))
    verify(query).setParameter("name", "%_")
    verify(query).setParameter("fromName", "from")
    verify(query).setParameter("toName", "to")
    verify(query).setFirstResult(20)
    verify(query).setMaxResults(10)
  }

  @Test fun `delete by rating invokes the database function and returns its id`() {
    val query = mock<Query>(defaultAnswer = Answers.RETURNS_SELF)
    whenever(manager.createNativeQuery("SELECT delete_route_by_rating(?1)")).thenReturn(query)
    whenever(query.singleResult).thenReturn(7)

    val result = repository.deleteOneByRating(5.0)

    assertEquals(7L, result)
    inOrder(manager, query) {
      verify(manager).flush()
      verify(manager).createNativeQuery("SELECT delete_route_by_rating(?1)")
      verify(query).setParameter(1, 5.0)
      verify(query).singleResult
      verify(manager).clear()
    }
  }

  @Test fun `delete by rating reports absence instead of returning an invalid id`() {
    val query = mock<Query>(defaultAnswer = Answers.RETURNS_SELF)
    whenever(manager.createNativeQuery("SELECT delete_route_by_rating(?1)")).thenReturn(query)
    whenever(query.singleResult).thenReturn(null)

    val error = assertFailsWith<EntityNotFoundException> { repository.deleteOneByRating(5.0) }

    assertEquals("Route with rating=5.0 not found", error.message)
    verify(manager).clear()
  }

  @Test fun `name operation binds substring and pagination to its SQL function`() {
    val query = mock<Query>(defaultAnswer = Answers.RETURNS_SELF)
    val route = mock<RouteEntity>()
    whenever(manager.createNativeQuery("SELECT * FROM get_routes_by_name_substring(?1, ?2, ?3)", RouteEntity::class.java)).thenReturn(query)
    whenever(query.resultList).thenReturn(listOf(route))

    val result = repository.findByNameSubstring("%_", 20, 10)

    assertEquals(listOf(route), result)
    verify(query).setParameter(1, "%_")
    verify(query).setParameter(2, 20)
    verify(query).setParameter(3, 10)
  }

  @Test fun `rating operation binds threshold and pagination to its SQL function`() {
    val query = mock<Query>(defaultAnswer = Answers.RETURNS_SELF)
    val route = mock<RouteEntity>()
    whenever(manager.createNativeQuery("SELECT * FROM get_routes_by_rating_greater(?1, ?2, ?3)", RouteEntity::class.java)).thenReturn(query)
    whenever(query.resultList).thenReturn(listOf(route))

    val result = repository.findByRatingGreaterThan(5.0, 20, 10)

    assertEquals(listOf(route), result)
    verify(query).setParameter(1, 5.0)
    verify(query).setParameter(2, 20)
    verify(query).setParameter(3, 10)
  }

  @Test fun `extreme operation preserves bigint ids and returns the first route`() {
    val query = mock<Query>(defaultAnswer = Answers.RETURNS_SELF)
    val route = mock<RouteEntity>()
    val id = Int.MAX_VALUE.toLong() + 10
    whenever(manager.createNativeQuery("SELECT * FROM get_extreme_route_between_locations(?1, ?2, ?3)", RouteEntity::class.java)).thenReturn(query)
    whenever(query.resultList).thenReturn(listOf(route))

    val result = repository.findExtremeBetweenLocations(id, id + 1, true)

    assertSame(route, result)
    verify(query).setParameter(1, id)
    verify(query).setParameter(2, id + 1)
    verify(query).setParameter(3, true)
  }

  @Test fun `extreme operation returns null when query is empty`() {
    val query = mock<Query>(defaultAnswer = Answers.RETURNS_SELF)
    whenever(manager.createNativeQuery(any<String>(), eq(RouteEntity::class.java))).thenReturn(query)
    whenever(query.resultList).thenReturn(emptyList<Any>())

    val result = repository.findExtremeBetweenLocations(1, 2, false)

    assertNull(result)
    verify(query).setParameter(3, false)
  }

  @Test fun `sorted operation binds whitelisted column and pagination`() {
    val query = mock<Query>(defaultAnswer = Answers.RETURNS_SELF)
    val route = mock<RouteEntity>()
    whenever(manager.createNativeQuery("SELECT * FROM get_routes_between_locations_sorted(?1, ?2, ?3, ?4, ?5)", RouteEntity::class.java)).thenReturn(query)
    whenever(query.resultList).thenReturn(listOf(route))

    val result = repository.findBetweenLocationsSorted(1, 2, RouteSortField.CREATION_DATE, 20, 10)

    assertEquals(listOf(route), result)
    verify(query).setParameter(1, 1L)
    verify(query).setParameter(2, 2L)
    verify(query).setParameter(3, "creation_date")
    verify(query).setParameter(4, 20)
    verify(query).setParameter(5, 10)
  }
}
