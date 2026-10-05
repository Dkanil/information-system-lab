package repository

import dto.CoordinatesDto
import entity.CoordinatesEntity

interface CoordinatesRepository {

  fun findAll(offset: Int, limit: Int): List<CoordinatesEntity>

  fun findById(id: Long): CoordinatesEntity?

  fun create(data: CoordinatesDto): Long

  fun update(id: Long, data: CoordinatesDto): Long

  fun deleteById(id: Long): Long
}
