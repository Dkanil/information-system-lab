package dto

data class RouteDto(
  val name: String,
  val coordinatesId: Long,
  val fromId: Long,
  val toId: Long,
  val distance: Double?,
  val rating: Double
)
