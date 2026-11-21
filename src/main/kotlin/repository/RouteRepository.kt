package repository

import dto.RouteDto
import entity.RouteEntity

interface RouteRepository {

  fun findAll(offset: Int, limit: Int): List<RouteEntity>

  fun search(filter: RouteFilter, sort: RouteTableSort, descending: Boolean, offset: Int, limit: Int): List<RouteEntity>

  fun findById(id: Int): RouteEntity?

  fun nameExists(name: String, exceptId: Int?): Boolean

  fun create(data: RouteDto): Long

  fun update(id: Int, data: RouteDto): Long

  fun deleteById(id: Int): Long

  fun count(): Long

  fun deleteOneByRating(rating: Double): Long

  fun findByNameSubstring(substring: String, offset: Int, limit: Int): List<RouteEntity>

  fun findByRatingGreaterThan(rating: Double, offset: Int, limit: Int): List<RouteEntity>

  fun findExtremeBetweenLocations(fromId: Long, toId: Long, shortest: Boolean): RouteEntity?

  fun findBetweenLocationsSorted(
    fromId: Long, toId: Long, sortField: RouteSortField, offset: Int, limit: Int
  ): List<RouteEntity>
}
