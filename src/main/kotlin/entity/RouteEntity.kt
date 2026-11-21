package entity

import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.ForeignKey
import jakarta.persistence.GeneratedValue
import jakarta.persistence.GenerationType
import jakarta.persistence.Id
import jakarta.persistence.JoinColumn
import jakarta.persistence.ManyToOne
import jakarta.persistence.PrePersist
import jakarta.persistence.PreUpdate
import jakarta.persistence.Table
import java.time.LocalDate

@Entity
@Table(name = "route")
class RouteEntity(
  @Column(name = "owner_id", updatable = false)
  var ownerId: Long? = null,

  @Id
  @GeneratedValue(strategy = GenerationType.IDENTITY)
  @Column(nullable = false)
  var id: Int? = null,

  @Column(nullable = false)
  var name: String,

  @ManyToOne(optional = false)
  @JoinColumn(
    name = "coordinates_id",
    nullable = false,
    foreignKey = ForeignKey(name = "fk_route_coordinates_id")
  )
  var coordinates: CoordinatesEntity,

  @Column(name = "creation_date", nullable = false, updatable = false)
  var creationDate: LocalDate? = null,

  @ManyToOne(optional = false)
  @JoinColumn(
    name = "from_id",
    nullable = false,
    foreignKey = ForeignKey(name = "fk_route_from_location_id")
  )
  var from: LocationEntity,

  @ManyToOne(optional = false)
  @JoinColumn(
    name = "to_id",
    nullable = false,
    foreignKey = ForeignKey(name = "fk_route_to_location_id")
  )
  var to: LocationEntity,

  @Column(nullable = true)
  var distance: Double?,

  @Column(nullable = false)
  var rating: Double
) {
  @PrePersist
  fun generateCreationDate() {
    creationDate = LocalDate.now()
    validate()
  }

  @PreUpdate
  fun validate() {
    require(distance == null || distance!!.isFinite()) { "Route.distance must be finite or null" }
    require(rating.isFinite()) { "Route.rating must be finite" }
    require(id == null || id!! > 0) { "Route.id must be greater than 0" }
    require(name.isNotEmpty()) { "Route.name must not be empty" }
    require(creationDate != null) { "Route.creationDate must not be null" }
    require(distance == null || (distance!! > 1)) { "Route.distance must be null or greater than 1" }
    require(rating > 0) { "Route.rating must be greater than 0" }
  }
}
