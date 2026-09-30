package org.example.domain

import java.util.Date

data class Route(
  val id: Long, // todo: Greater than 0, unique, auto-generated
  val name: String, // todo: Can't be empty
  val coordinates: Coordinates,
  val creationDate: Date, // todo: Auto-generated
  val from: Location,
  val to: Location,
  val distance: Long?, // todo: Greater than 1
  val rating: Float, // todo: Greater than 0
)









