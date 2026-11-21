package repository

import dto.LocationDto
import entity.LocationEntity
import jakarta.persistence.EntityManager
import jakarta.persistence.EntityNotFoundException
import org.springframework.stereotype.Repository
import service.ObjectAccess

@Repository
class JpaLocationRepository(private val entityManager: EntityManager, private val access: ObjectAccess) : LocationRepository {

  override fun findAll(offset: Int, limit: Int, descending: Boolean): List<LocationEntity> {
    val direction = if (descending) "DESC" else "ASC"
    return entityManager.createQuery(
      "SELECT l FROM LocationEntity l WHERE ${access.ownerFilter("l")} ORDER BY l.name $direction, l.id ASC",
      LocationEntity::class.java
    ).setFirstResult(offset).setMaxResults(limit).resultList
  }

  override fun findByNameSubstring(
    substring: String,
    offset: Int,
    limit: Int,
    descending: Boolean
  ): List<LocationEntity> {
    val direction = if (descending) "DESC" else "ASC"
    return entityManager.createQuery(
      "SELECT l FROM LocationEntity l WHERE ${access.ownerFilter("l")} AND LOCATE(LOWER(:name), LOWER(COALESCE(l.name, ''))) > 0 ORDER BY l.name $direction, l.id ASC",
      LocationEntity::class.java
    ).setParameter("name", substring).setFirstResult(offset).setMaxResults(limit).resultList
  }

  override fun findById(id: Long): LocationEntity? = entityManager.find(LocationEntity::class.java, id)?.takeIf { access.canAccess(it.ownerId) }

  override fun deleteById(id: Long): Long {
    val location = findById(id) ?: throw EntityNotFoundException("Location with id=$id not found")
    entityManager.remove(location)
    return id
  }

  override fun create(data: LocationDto): Long {
    val location = with(data) { LocationEntity(ownerId = access.userId, x = x, y = y, z = z, name = name) }
    entityManager.persist(location)
    entityManager.flush()
    return location.id ?: throw IllegalStateException("Location.id was not generated after persistence")
  }

  override fun update(id: Long, data: LocationDto): Long {
    val location = findById(id) ?: throw EntityNotFoundException("Location with id=$id not found")
    location.update(data)
    return id
  }

  private fun LocationEntity.update(data: LocationDto) {
    x = data.x
    y = data.y
    z = data.z
    name = data.name
  }
}
