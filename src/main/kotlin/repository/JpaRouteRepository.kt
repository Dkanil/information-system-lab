package repository

import dto.RouteDto
import entity.CoordinatesEntity
import entity.LocationEntity
import entity.RouteEntity
import jakarta.persistence.EntityManager
import jakarta.persistence.EntityNotFoundException
import jakarta.persistence.Query
import org.springframework.http.HttpStatus.BAD_REQUEST
import org.springframework.stereotype.Repository
import org.springframework.web.server.ResponseStatusException
import service.ObjectAccess

@Repository
class JpaRouteRepository(private val entityManager: EntityManager, private val access: ObjectAccess) : RouteRepository {
  override fun findAll(offset: Int, limit: Int): List<RouteEntity> = entityManager.createQuery(
    "SELECT r FROM RouteEntity r WHERE ${access.ownerFilter("r")} ORDER BY r.id", RouteEntity::class.java
  ).setFirstResult(offset).setMaxResults(limit).resultList

  override fun search(
    filter: RouteFilter, sort: RouteTableSort, descending: Boolean, offset: Int, limit: Int
  ): List<RouteEntity> {
    val direction = if (descending) "DESC" else "ASC"
    return entityManager.createQuery(
      """SELECT r FROM RouteEntity r
         WHERE ${access.ownerFilter("r")} AND LOCATE(LOWER(:name), LOWER(r.name)) > 0
           AND LOCATE(LOWER(:fromName), LOWER(COALESCE(r.from.name, ''))) > 0
           AND LOCATE(LOWER(:toName), LOWER(COALESCE(r.to.name, ''))) > 0
         ORDER BY ${sort.path} $direction, r.id ASC""", RouteEntity::class.java
    ).setParameter("name", filter.name)
      .setParameter("fromName", filter.fromName)
      .setParameter("toName", filter.toName)
      .setFirstResult(offset).setMaxResults(limit).resultList
  }

  override fun findById(id: Int): RouteEntity? =
    entityManager.find(RouteEntity::class.java, id)?.takeIf { access.canAccess(it.ownerId) }

  override fun nameExists(name: String, exceptId: Int?): Boolean {
    val exclusion = if (exceptId == null) "" else " AND r.id <> :id"
    val query = entityManager.createQuery(
      "SELECT r.id FROM RouteEntity r WHERE r.name = :name$exclusion", Int::class.javaObjectType
    ).setParameter("name", name).setMaxResults(1)
    if (exceptId != null) query.setParameter("id", exceptId)
    return query.resultList.isNotEmpty()
  }

  override fun count(): Long = entityManager.createQuery(
    "SELECT COUNT(r) FROM RouteEntity r WHERE ${access.ownerFilter("r")}", Long::class.javaObjectType
  ).singleResult

  override fun deleteById(id: Int): Long {
    val route = findById(id) ?: throw EntityNotFoundException("Route with id=$id not found")
    entityManager.remove(route)
    return id.toLong()
  }

  override fun create(data: RouteDto): Long {
    val coordinates = findCoordinatesById(data.coordinatesId)
    val from = findLocationById(data.fromId)
    val to = findLocationById(data.toId)
    val route = RouteEntity(
      ownerId = access.userId,
      name = data.name,
      coordinates = coordinates,
      from = from,
      to = to,
      distance = data.distance,
      rating = data.rating
    )
    validateOwners(route.ownerId, coordinates, from, to)
    entityManager.persist(route)
    entityManager.flush()
    return route.id!!.toLong()
  }

  override fun update(id: Int, data: RouteDto): Long {
    val route = findById(id)
      ?: throw EntityNotFoundException("Route with id=$id not found")
    route.update(data)
    return id.toLong()
  }

  override fun deleteOneByRating(rating: Double): Long {
    val deletedId = entityManager.createNativeQuery("SELECT delete_route_by_rating(?1, ?2)")
      .setParameter(1, rating)
      .setParameter(2, visibleOwner())
      .singleResult as Number?
    entityManager.clear()
    return deletedId?.toLong() ?: throw EntityNotFoundException("Route with rating=$rating not found")
  }

  override fun findByNameSubstring(substring: String, offset: Int, limit: Int): List<RouteEntity> =
    entityManager.createNativeQuery(
      "SELECT * FROM get_routes_by_name_substring(?1, ?2, ?3, ?4)",
      RouteEntity::class.java
    )
      .setParameter(1, substring)
      .setParameter(2, offset)
      .setParameter(3, limit)
      .setParameter(4, visibleOwner())
      .routes()

  override fun findByRatingGreaterThan(rating: Double, offset: Int, limit: Int): List<RouteEntity> {
    return entityManager.createNativeQuery(
      "SELECT * FROM get_routes_by_rating_greater(?1, ?2, ?3, ?4)",
      RouteEntity::class.java
    )
      .setParameter(1, rating)
      .setParameter(2, offset)
      .setParameter(3, limit)
      .setParameter(4, visibleOwner())
      .routes()
  }

  override fun findExtremeBetweenLocations(fromId: Long, toId: Long, shortest: Boolean): RouteEntity? {
    return entityManager.createNativeQuery(
      "SELECT * FROM get_extreme_route_between_locations(?1, ?2, ?3, ?4)", RouteEntity::class.java
    ).setParameter(1, fromId)
      .setParameter(2, toId)
      .setParameter(3, shortest)
      .setParameter(4, visibleOwner())
      .routes().firstOrNull()
  }

  override fun findBetweenLocationsSorted(
    fromId: Long, toId: Long, sortField: RouteSortField, offset: Int, limit: Int
  ): List<RouteEntity> {
    return entityManager.createNativeQuery(
      "SELECT * FROM get_routes_between_locations_sorted(?1, ?2, ?3, ?4, ?5, ?6)",
      RouteEntity::class.java
    ).setParameter(1, fromId)
      .setParameter(2, toId)
      .setParameter(3, sortField.columnName)
      .setParameter(4, offset)
      .setParameter(5, limit)
      .setParameter(6, visibleOwner())
      .routes()
  }

  private fun findCoordinatesById(id: Long): CoordinatesEntity =
    entityManager.find(CoordinatesEntity::class.java, id)?.takeIf { access.canAccess(it.ownerId) }
      ?: throw EntityNotFoundException("Coordinates with id=$id not found")

  private fun findLocationById(id: Long): LocationEntity =
    entityManager.find(LocationEntity::class.java, id)?.takeIf { access.canAccess(it.ownerId) }
      ?: throw EntityNotFoundException("Location with id=$id not found")

  private fun RouteEntity.update(data: RouteDto) {
    val coordinates = findCoordinatesById(data.coordinatesId)
    val from = findLocationById(data.fromId)
    val to = findLocationById(data.toId)
    validateOwners(ownerId, coordinates, from, to)
    name = data.name
    this.coordinates = coordinates
    this.from = from
    this.to = to
    distance = data.distance
    rating = data.rating
  }

  private fun validateOwners(ownerId: Long?, coordinates: CoordinatesEntity, from: LocationEntity, to: LocationEntity) {
    if (coordinates.ownerId != ownerId || from.ownerId != ownerId || to.ownerId != ownerId) {
      throw ResponseStatusException(BAD_REQUEST, "Route and related objects must have the same owner")
    }
  }

  private fun visibleOwner(): Long? = if (access.isAdmin) null else access.userId

  private fun Query.routes(): List<RouteEntity> = resultList.map { RouteEntity::class.java.cast(it) }
}
