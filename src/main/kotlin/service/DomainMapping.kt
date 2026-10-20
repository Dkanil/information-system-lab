package service

import domain.Coordinates
import domain.Location
import domain.Route
import entity.CoordinatesEntity
import entity.LocationEntity
import entity.RouteEntity

internal fun CoordinatesEntity.toDto(): Coordinates = Coordinates(
  id = checkNotNull(id) { "Persisted coordinates have no id" },
  x = x,
  y = y
)

internal fun LocationEntity.toDto(): Location = Location(
  id = checkNotNull(id) { "Persisted location has no id" },
  x = x,
  y = y,
  z = z,
  name = name
)

internal fun RouteEntity.toDto(): Route = Route(
  id = checkNotNull(id) { "Persisted route has no id" },
  name = name,
  coordinates = coordinates.toDto(),
  creationDate = checkNotNull(creationDate) { "Persisted route has no creation date" },
  from = from.toDto(),
  to = to.toDto(),
  distance = distance,
  rating = rating
)
