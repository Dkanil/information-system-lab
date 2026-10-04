package org.example.domain

import java.time.LocalDate

data class Route(
  val id: Int, // todo: Greater than 0, unique, auto-generated
  val name: String, // todo: Can't be empty
  val coordinates: Coordinates,
  val creationDate: LocalDate, // todo: Auto-generated
  val from: Location,
  val to: Location,
  val distance: Double?, // todo: Greater than 1
  val rating: Double, // todo: Greater than 0
)









