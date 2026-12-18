package repository

import jakarta.persistence.EntityManager
import domain.ImportFileState
import domain.ImportFileState.ABSENT
import domain.ImportFileState.CLEANUP
import domain.ImportFileState.READY
import domain.ImportRecord
import domain.ImportStatus
import domain.ImportStatus.FAILED
import domain.ImportStatus.SUCCESS
import org.springframework.stereotype.Repository
import org.springframework.transaction.annotation.Transactional
import service.ObjectAccess

@Repository
class ImportRepository(
  private val entityManager: EntityManager,
  private val access: ObjectAccess
) {
  fun record(addedCount: Int?): Long {
    val status = if (addedCount == null) FAILED else SUCCESS
    return (entityManager.createNativeQuery(
      """INSERT INTO route_import(user_id, status, added_count, file_state)
        VALUES (?1, ?2, CAST(?3 AS INTEGER), ?4) RETURNING id"""
    ).setParameter(1, access.userId)
      .setParameter(2, status.name)
      .setParameter(3, addedCount)
      .setParameter(4, ABSENT.name)
      .singleResult as Number).toLong()
  }

  @Transactional
  fun reserve(key: String): Long = (entityManager.createNativeQuery(
    """INSERT INTO route_import(user_id, status, object_key, file_state, started_at)
       VALUES (?1, 'PENDING', ?2, 'STAGED', now()) RETURNING id"""
  ).setParameter(1, access.userId).setParameter(2, key)
    .singleResult as Number).toLong()

  fun lockPending(id: Long) {
    check(
      entityManager.createNativeQuery("SELECT id FROM route_import WHERE id=?1 AND status='PENDING' FOR UPDATE")
        .setParameter(1, id)
        .resultList.isNotEmpty()
    ) { "Import is no longer pending" }
  }

  fun finish(id: Long, count: Int, stored: Boolean) {
    val success = count > 0
    val status = if (success) SUCCESS else FAILED
    val fileState = if (success && stored) READY else CLEANUP
    check(
      entityManager.createNativeQuery(
        """UPDATE route_import SET status=?2, added_count=NULLIF(?3,0), file_state=?4
         WHERE id=?1 AND status='PENDING'"""
      ).setParameter(1, id).setParameter(2, status.name).setParameter(3, count).setParameter(4, fileState.name)
        .executeUpdate() == 1
    )
  }

  fun recoverableIds(): List<Long> = entityManager.createNativeQuery(
    """SELECT id FROM route_import WHERE (status='PENDING' AND started_at < now() - interval '1 minute')
       OR file_state='CLEANUP' ORDER BY started_at, id LIMIT 50"""
  ).resultList.map { (it as Number).toLong() }

  fun lockForCleanup(id: Long): String? = entityManager.createNativeQuery(
    """SELECT object_key FROM route_import WHERE id=?1 AND (status='PENDING' OR file_state='CLEANUP')
       FOR UPDATE SKIP LOCKED"""
  ).setParameter(1, id)
    .resultList.firstOrNull() as String?

  fun cleanupState(id: Long, removed: Boolean) {
    val fileState = if (removed) ABSENT else CLEANUP
    entityManager.createNativeQuery(
      """UPDATE route_import SET status=CASE WHEN status='PENDING' THEN 'FAILED' ELSE status END,
      file_state=?2 WHERE id=?1"""
    ).setParameter(1, id).setParameter(2, fileState.name)
      .executeUpdate()
  }

  fun downloadKey(id: Long): String? {
    val owner = if (access.isAdmin) "" else "AND user_id=?2"
    val query = entityManager.createNativeQuery(
      "SELECT object_key FROM route_import WHERE id=?1 AND file_state='READY' $owner"
    ).setParameter(1, id)
    if (!access.isAdmin) query.setParameter(2, access.userId)
    return query.resultList.firstOrNull() as String?
  }

  fun history(offset: Int, limit: Int): List<ImportRecord> {
    val filter = if (access.isAdmin) "" else "WHERE i.user_id = ?1"
    val query = entityManager.createNativeQuery(
      """SELECT i.id, i.status, u.username, i.added_count, i.file_state FROM route_import i
         JOIN app_user u ON u.id = i.user_id $filter ORDER BY i.id DESC"""
    )
    if (!access.isAdmin) query.setParameter(1, access.userId)
    return query.setFirstResult(offset).setMaxResults(limit).resultList.map {
      val row = it as Array<*>
      val fileState = ImportFileState.valueOf(row[4] as String)
      ImportRecord(
        (row[0] as Number).toLong(),
        ImportStatus.valueOf(row[1] as String),
        row[2] as String,
        (row[3] as Number?)?.toInt(),
        fileState == READY,
        fileState
      )
    }
  }
}
