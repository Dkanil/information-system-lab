package repository

enum class RouteSortField(val columnName: String) { // todo remove?
  ID("id"),
  NAME("name"),
  COORDINATES("coordinates_id"),
  CREATION_DATE("creation_date"),
  FROM("from_id"),
  TO("to_id"),
  DISTANCE("distance"),
  RATING("rating")
}
