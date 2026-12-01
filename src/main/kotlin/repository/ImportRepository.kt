package repository

import jakarta.persistence.EntityManager
import org.springframework.stereotype.Repository
import org.springframework.transaction.annotation.Transactional
import service.ObjectAccess

data class ImportRecord(val id: Long, val status: String, val username: String, val addedCount: Int?)

@Repository
class ImportRepository(private val em: EntityManager, private val access: ObjectAccess) {
  @Transactional
  fun record(addedCount: Int?): Long {
    val status = if (addedCount == null) "FAILED" else "SUCCESS"
    return (em.createNativeQuery(
      "INSERT INTO route_import(user_id, status, added_count) VALUES (?1, ?2, CAST(?3 AS INTEGER)) RETURNING id"
    ).setParameter(1, access.userId).setParameter(2, status).setParameter(3, addedCount).singleResult as Number).toLong()
  }

  @Transactional(readOnly = true)
  fun history(offset: Int, limit: Int): List<ImportRecord> {
    val filter = if (access.isAdmin) "" else "WHERE i.user_id = ?1"
    val query = em.createNativeQuery(
      """SELECT i.id, i.status, u.username, i.added_count FROM route_import i
         JOIN app_user u ON u.id = i.user_id $filter ORDER BY i.id DESC"""
    )
    if (!access.isAdmin) query.setParameter(1, access.userId)
    return query.setFirstResult(offset).setMaxResults(limit).resultList.map {
      val row = it as Array<*>
      ImportRecord((row[0] as Number).toLong(), row[1] as String, row[2] as String, (row[3] as Number?)?.toInt())
    }
  }
}
