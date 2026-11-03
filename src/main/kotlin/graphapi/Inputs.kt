package graphapi

import domain.ActionException
import domain.ErrorResult
import domain.ErrorType
import dto.LocationDto
import dto.RouteDto
import repository.RouteFilter

data class RouteInput(
  val name: String, val coordinatesId: String, val fromId: String, val toId: String,
  val distance: Double?, val rating: Double
) {
  fun toDto() = RouteDto(name, longId(coordinatesId), longId(fromId), longId(toId), distance, rating)
}

data class LocationInput(val x: Long, val y: Double, val z: Long, val name: String?) {
  fun toDto(): LocationDto {
    if (!y.toFloat().isFinite()) invalid("Y is outside the supported float range")
    return LocationDto(x, y.toFloat(), z, name)
  }
}

data class RouteFilterInput(
  val name: String = "", val fromName: String = "", val toName: String = ""
) {
  fun toFilter() = RouteFilter(name, fromName, toName)
}

internal fun invalid(message: String): Nothing =
  throw ActionException(ErrorResult(listOf(message), ErrorType.VALIDATION))

internal fun longId(value: String): Long = value.toLongOrNull()?.takeIf { it > 0 }
  ?: invalid("ID must be a positive 64-bit integer")

internal fun routeId(value: String): Int = value.toIntOrNull()?.takeIf { it > 0 }
  ?: invalid("Route ID must be a positive 32-bit integer")
