package repository

import dto.LocationDto
import entity.LocationEntity

interface LocationRepository {

  fun findAll(offset: Int, limit: Int, descending: Boolean = false): List<LocationEntity>

  fun findByNameSubstring(substring: String, offset: Int, limit: Int, descending: Boolean): List<LocationEntity>

  fun findById(id: Long): LocationEntity?

  fun create(data: LocationDto): Long

  fun update(id: Long, data: LocationDto): Long

  fun deleteById(id: Long): Long
}
