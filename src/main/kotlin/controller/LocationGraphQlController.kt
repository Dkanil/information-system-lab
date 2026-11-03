package controller

import domain.valueOrThrow
import graphapi.LocationInput
import graphapi.longId
import org.springframework.graphql.data.method.annotation.Argument
import org.springframework.graphql.data.method.annotation.MutationMapping
import org.springframework.graphql.data.method.annotation.QueryMapping
import org.springframework.stereotype.Controller
import service.LocationService
import service.ObjectMutationService

@Controller
class LocationGraphQlController(private val service: LocationService, private val mutations: ObjectMutationService) {
  @QueryMapping
  fun location(@Argument id: String) = service.findById(longId(id)).valueOrThrow()

  @QueryMapping
  fun locations(@Argument name: String, @Argument descending: Boolean, @Argument offset: Int, @Argument limit: Int) =
    service.findByNameSubstring(name, offset, limit, descending).valueOrThrow()

  @MutationMapping
  fun createLocation(@Argument input: LocationInput) = mutations.createLocation(input.toDto())

  @MutationMapping
  fun updateLocation(@Argument id: String, @Argument input: LocationInput) = mutations.updateLocation(longId(id), input.toDto())

  @MutationMapping
  fun deleteLocation(@Argument id: String) = service.delete(longId(id)).valueOrThrow()
}
