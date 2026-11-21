package entity

import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.GeneratedValue
import jakarta.persistence.GenerationType
import jakarta.persistence.Id
import jakarta.persistence.PrePersist
import jakarta.persistence.PreUpdate
import jakarta.persistence.Table

@Entity
@Table(name = "coordinates")
class CoordinatesEntity(
  @Column(name = "owner_id", updatable = false)
  var ownerId: Long? = null,

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  @Column(nullable = false)
  var id: Long? = null,

  @Column(nullable = false)
  var x: Double,

  @Column(nullable = false)
  var y: Double
) {
  @PrePersist
  @PreUpdate
  fun validate() {
    require(x.isFinite() && y.isFinite()) { "Coordinates must be finite" }
    require(x > -558) { "Coordinates.x must be greater than -558" }
    require(y > -844) { "Coordinates.y must be greater than -844" }
  }
}
