package entity

import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.GeneratedValue
import jakarta.persistence.GenerationType
import jakarta.persistence.Id
import jakarta.persistence.Table
import jakarta.persistence.PrePersist
import jakarta.persistence.PreUpdate

@Entity
@Table(name = "location")
class LocationEntity(
  @Column(name = "owner_id", updatable = false)
  var ownerId: Long? = null,

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  @Column(nullable = false)
  var id: Long? = null,

  @Column(nullable = false)
  var x: Long,

  @Column(nullable = false)
  var y: Float,

  @Column(nullable = false)
  var z: Long,

  @Column(nullable = true)
  var name: String?
) {
  @PrePersist
  @PreUpdate
  fun validate() {
    require(y.isFinite()) { "Location.y must be finite" }
    require(name == null || name!!.length <= 255) { "Location.name must contain at most 255 characters" }
  }
}
