package controller

import domain.valueOrThrow
import dto.CoordinatesDto
import graphapi.longId
import org.springframework.graphql.data.method.annotation.Argument
import org.springframework.graphql.data.method.annotation.MutationMapping
import org.springframework.graphql.data.method.annotation.QueryMapping
import org.springframework.stereotype.Controller
import service.CoordinatesService
import service.ObjectMutationService

@Controller
class CoordinatesGraphQlController(private val service: CoordinatesService, private val mutations: ObjectMutationService) {
  @QueryMapping
  fun coordinate(@Argument id: String) = service.findById(longId(id)).valueOrThrow()

  @QueryMapping
  fun coordinates(@Argument offset: Int, @Argument limit: Int) = service.findAll(offset, limit).valueOrThrow()

  @MutationMapping
  fun createCoordinates(@Argument input: CoordinatesDto) = mutations.createCoordinates(input)

  @MutationMapping
  fun updateCoordinates(@Argument id: String, @Argument input: CoordinatesDto) = mutations.updateCoordinates(longId(id), input)

  @MutationMapping
  fun deleteCoordinates(@Argument id: String) = service.delete(longId(id)).valueOrThrow()
}
