package entity

import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.GeneratedValue
import jakarta.persistence.GenerationType
import jakarta.persistence.Id
import jakarta.persistence.Table

@Entity
@Table(name = "location")
class LocationEntity(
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
)
