package repository

import dto.RouteDto
import entity.CoordinatesEntity
import entity.LocationEntity
import entity.RouteEntity
import jakarta.persistence.EntityManager
import jakarta.persistence.EntityNotFoundException
import org.springframework.stereotype.Repository
import org.springframework.transaction.annotation.Transactional

@Repository
@Transactional(readOnly = true)
open class JpaRouteRepository(private val entityManager: EntityManager) : RouteRepository {
  override fun findAll(offset: Int, limit: Int): List<RouteEntity> = entityManager.createQuery(
    "SELECT r FROM RouteEntity r ORDER BY r.id", RouteEntity::class.java
  ).setFirstResult(offset).setMaxResults(limit).resultList

  override fun findById(id: Int): RouteEntity? = entityManager.find(RouteEntity::class.java, id)

  override fun count(): Long = entityManager.createQuery(
    "SELECT COUNT(r) FROM RouteEntity r", Long::class.javaObjectType
  ).singleResult

  @Transactional
  override fun deleteById(id: Int): Long {
    val route = findById(id) ?: throw EntityNotFoundException("Route with id=$id not found")
    entityManager.remove(route)
    entityManager.flush()
    entityManager.clear()
    return id.toLong()
  }

  @Transactional
  override fun create(data: RouteDto): Long {
    val coordinates = entityManager.find(CoordinatesEntity::class.java, data.coordinatesId)
      ?: throw EntityNotFoundException("Coordinates with id=${data.coordinatesId} not found")
    val from = entityManager.find(LocationEntity::class.java, data.fromId)
      ?: throw EntityNotFoundException("Location with id=${data.fromId} not found")
    val to = entityManager.find(LocationEntity::class.java, data.toId)
      ?: throw EntityNotFoundException("Location with id=${data.toId} not found")
    val route = RouteEntity(
      name = data.name,
      coordinates = coordinates,
      from = from,
      to = to,
      distance = data.distance,
      rating = data.rating
    )
    entityManager.persist(route)
    entityManager.flush()
    return route.id!!.toLong()
  }

  @Transactional
  override fun update(id: Int, data: RouteDto): Long {
    val route = findById(id)
      ?: throw EntityNotFoundException("Route with id=$id not found")
    route.update(data)
    return id.toLong()
  }

  @Transactional
  override fun deleteOneByRating(rating: Double): Long {
    entityManager.flush()
    val deletedId = entityManager.createNativeQuery("SELECT delete_route_by_rating(?1)")
      .setParameter(1, rating)
      .singleResult as Number?
    entityManager.clear()
    return deletedId?.toLong() ?: throw EntityNotFoundException("Route with rating=$rating not found")
  }

  override fun findByNameSubstring(substring: String, offset: Int, limit: Int): List<RouteEntity> =
    queryRoutes("SELECT * FROM get_routes_by_name_substring(?1, ?2, ?3)", substring, offset, limit)

  override fun findByRatingGreaterThan(rating: Double, offset: Int, limit: Int): List<RouteEntity> {
    return queryRoutes("SELECT * FROM get_routes_by_rating_greater(?1, ?2, ?3)", rating, offset, limit)
  }

  override fun findExtremeBetweenLocations(fromId: Long, toId: Long, shortest: Boolean): RouteEntity? {
    return queryRoutes(
      "SELECT * FROM get_extreme_route_between_locations(?1, ?2, ?3)", fromId, toId, shortest
    ).firstOrNull()
  }

  override fun findBetweenLocationsSorted(
    fromId: Long, toId: Long, sortField: RouteSortField, offset: Int, limit: Int
  ): List<RouteEntity> {
    return queryRoutes(
      "SELECT * FROM get_routes_between_locations_sorted(?1, ?2, ?3, ?4, ?5)",
      fromId, toId, sortField.columnName, offset, limit
    )
  }

  private fun RouteEntity.update(data: RouteDto) {
    val coordinates = entityManager.find(CoordinatesEntity::class.java, data.coordinatesId)
      ?: throw EntityNotFoundException("Coordinates with id=${data.coordinatesId} not found")
    val from = entityManager.find(LocationEntity::class.java, data.fromId)
      ?: throw EntityNotFoundException("Location with id=${data.fromId} not found")
    val to = entityManager.find(LocationEntity::class.java, data.toId)
      ?: throw EntityNotFoundException("Location with id=${data.toId} not found")
    name = data.name
    this.coordinates = coordinates
    this.from = from
    this.to = to
    distance = data.distance
    rating = data.rating
  }

  private fun queryRoutes(sql: String, vararg parameters: Any): List<RouteEntity> {
    val query = entityManager.createNativeQuery(sql, RouteEntity::class.java)
    parameters.forEachIndexed { index, parameter -> query.setParameter(index + 1, parameter) }
    return query.resultList.map { RouteEntity::class.java.cast(it) }
  }
}
