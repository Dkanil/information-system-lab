package domain

data class Location(
  val x: Long,
  val y: Float,
  val z: Long,
  val name: String? // todo max len = 255
)
