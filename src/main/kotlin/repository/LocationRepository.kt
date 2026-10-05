package repository

import dto.LocationDto
import entity.LocationEntity

interface LocationRepository {

  fun findAll(offset: Int, limit: Int): List<LocationEntity>

  fun findById(id: Long): LocationEntity?

  fun create(data: LocationDto): Long

  fun update(id: Long, data: LocationDto): Long

  fun deleteById(id: Long): Long
}
