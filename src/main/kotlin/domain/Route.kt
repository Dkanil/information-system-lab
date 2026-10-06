package domain

import java.time.LocalDate

data class Route(
  val id: Int,
  val name: String,
  val coordinates: Coordinates,
  val creationDate: LocalDate,
  val from: Location,
  val to: Location,
  val distance: Double?,
  val rating: Double,
)
