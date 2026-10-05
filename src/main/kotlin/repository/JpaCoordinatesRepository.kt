package repository

import dto.CoordinatesDto
import entity.CoordinatesEntity
import jakarta.persistence.EntityManager
import jakarta.persistence.EntityNotFoundException
import org.springframework.stereotype.Repository
import org.springframework.transaction.annotation.Transactional

@Repository
@Transactional(readOnly = true)
open class JpaCoordinatesRepository(private val entityManager: EntityManager) : CoordinatesRepository {

  override fun findAll(offset: Int, limit: Int): List<CoordinatesEntity> = entityManager.createQuery(
    "SELECT c FROM CoordinatesEntity c ORDER BY c.id", CoordinatesEntity::class.java
  ).setFirstResult(offset).setMaxResults(limit).resultList

  override fun findById(id: Long): CoordinatesEntity? = entityManager.find(CoordinatesEntity::class.java, id)

  @Transactional
  override fun deleteById(id: Long): Long {
    val coordinates = findById(id) ?: throw EntityNotFoundException("Coordinates with id=$id not found")
    entityManager.remove(coordinates)
    return id
  }

  @Transactional
  override fun create(data: CoordinatesDto): Long {
    val coordinates = CoordinatesEntity(x = data.x, y = data.y)
    entityManager.persist(coordinates)
    entityManager.flush()
    return coordinates.id!!
  }

  @Transactional
  override fun update(id: Long, data: CoordinatesDto): Long {
    val coordinates = findById(id) ?: throw EntityNotFoundException("Coordinates with id=$id not found")
    coordinates.update(data)
    return id
  }

  private fun CoordinatesEntity.update(data: CoordinatesDto) {
    x = data.x
    y = data.y
  }
}
