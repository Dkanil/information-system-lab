package service

import domain.valueOrThrow
import dto.CoordinatesDto
import dto.LocationDto
import dto.RouteDto
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Isolation
import org.springframework.transaction.annotation.Transactional

@Service
class ObjectMutationService(
  private val routes: RouteService,
  private val coordinates: CoordinatesService,
  private val locations: LocationService
) {
  @Transactional(isolation = Isolation.SERIALIZABLE)
  fun createRoute(input: RouteDto) = routes.findById(routes.create(input).valueOrThrow().toInt()).valueOrThrow()

  @Transactional(isolation = Isolation.SERIALIZABLE)
  fun updateRoute(id: Int, input: RouteDto): domain.Route {
    routes.update(id, input).valueOrThrow()
    return routes.findById(id).valueOrThrow()
  }

  @Transactional
  fun createCoordinates(input: CoordinatesDto) = coordinates.findById(coordinates.create(input).valueOrThrow()).valueOrThrow()

  @Transactional
  fun updateCoordinates(id: Long, input: CoordinatesDto): domain.Coordinates {
    coordinates.update(id, input).valueOrThrow()
    return coordinates.findById(id).valueOrThrow()
  }

  @Transactional
  fun createLocation(input: LocationDto) = locations.findById(locations.create(input).valueOrThrow()).valueOrThrow()

  @Transactional
  fun updateLocation(id: Long, input: LocationDto): domain.Location {
    locations.update(id, input).valueOrThrow()
    return locations.findById(id).valueOrThrow()
  }
}
