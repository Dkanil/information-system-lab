package repository

import dto.RouteDto
import entity.CoordinatesEntity
import entity.LocationEntity
import entity.RouteEntity
import jakarta.persistence.EntityManager
import jakarta.persistence.EntityNotFoundException
import jakarta.persistence.Query
import org.springframework.stereotype.Repository
import org.springframework.transaction.annotation.Transactional

@Repository
@Transactional(readOnly = true)
class JpaRouteRepository(private val entityManager: EntityManager) : RouteRepository {
  override fun findAll(offset: Int, limit: Int): List<RouteEntity> = entityManager.createQuery(
    "SELECT r FROM RouteEntity r ORDER BY r.id", RouteEntity::class.java
  ).setFirstResult(offset).setMaxResults(limit).resultList

  override fun search(
    filter: RouteFilter, sort: RouteTableSort, descending: Boolean, offset: Int, limit: Int
  ): List<RouteEntity> {
    val direction = if (descending) "DESC" else "ASC"
    return entityManager.createQuery(
      """SELECT r FROM RouteEntity r
         WHERE LOCATE(LOWER(:name), LOWER(r.name)) > 0
           AND LOCATE(LOWER(:fromName), LOWER(COALESCE(r.from.name, ''))) > 0
           AND LOCATE(LOWER(:toName), LOWER(COALESCE(r.to.name, ''))) > 0
         ORDER BY ${sort.path} $direction, r.id ASC""", RouteEntity::class.java
    ).setParameter("name", filter.name)
      .setParameter("fromName", filter.fromName)
      .setParameter("toName", filter.toName)
      .setFirstResult(offset).setMaxResults(limit).resultList
  }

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
    val coordinates = findCoordinatesById(data.coordinatesId)
    val from = findLocationById(data.fromId)
    val to = findLocationById(data.toId)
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
    entityManager.createNativeQuery("SELECT * FROM get_routes_by_name_substring(?1, ?2, ?3)", RouteEntity::class.java)
      .setParameter(1, substring)
      .setParameter(2, offset)
      .setParameter(3, limit)
      .routes()

  override fun findByRatingGreaterThan(rating: Double, offset: Int, limit: Int): List<RouteEntity> {
    return entityManager.createNativeQuery("SELECT * FROM get_routes_by_rating_greater(?1, ?2, ?3)", RouteEntity::class.java)
      .setParameter(1, rating)
      .setParameter(2, offset)
      .setParameter(3, limit)
      .routes()
  }

  override fun findExtremeBetweenLocations(fromId: Long, toId: Long, shortest: Boolean): RouteEntity? {
    return entityManager.createNativeQuery(
      "SELECT * FROM get_extreme_route_between_locations(?1, ?2, ?3)", RouteEntity::class.java
    ).setParameter(1, fromId)
      .setParameter(2, toId)
      .setParameter(3, shortest)
      .routes().firstOrNull()
  }

  override fun findBetweenLocationsSorted(
    fromId: Long, toId: Long, sortField: RouteSortField, offset: Int, limit: Int
  ): List<RouteEntity> {
    return entityManager.createNativeQuery(
      "SELECT * FROM get_routes_between_locations_sorted(?1, ?2, ?3, ?4, ?5)",
      RouteEntity::class.java
    ).setParameter(1, fromId)
      .setParameter(2, toId)
      .setParameter(3, sortField.columnName)
      .setParameter(4, offset)
      .setParameter(5, limit)
      .routes()
  }

  private fun findCoordinatesById(id: Long): CoordinatesEntity =
    entityManager.find(CoordinatesEntity::class.java, id)
      ?: throw EntityNotFoundException("Coordinates with id=$id not found")

  private fun findLocationById(id: Long): LocationEntity =
    entityManager.find(LocationEntity::class.java, id)
      ?: throw EntityNotFoundException("Location with id=$id not found")

  private fun RouteEntity.update(data: RouteDto) {
    val coordinates = findCoordinatesById(data.coordinatesId)
    val from = findLocationById(data.fromId)
    val to = findLocationById(data.toId)
    name = data.name
    this.coordinates = coordinates
    this.from = from
    this.to = to
    distance = data.distance
    rating = data.rating
  }

  private fun Query.routes(): List<RouteEntity> = resultList.map { RouteEntity::class.java.cast(it) }
}
