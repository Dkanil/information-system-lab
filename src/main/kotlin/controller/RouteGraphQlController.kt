package controller

import domain.valueOrThrow
import graphapi.RouteFilterInput
import graphapi.RouteInput
import graphapi.longId
import graphapi.routeId
import org.springframework.graphql.data.method.annotation.Argument
import org.springframework.graphql.data.method.annotation.MutationMapping
import org.springframework.graphql.data.method.annotation.QueryMapping
import org.springframework.stereotype.Controller
import repository.RouteFilter
import repository.RouteSortField
import repository.RouteTableSort
import service.ObjectMutationService
import service.RouteService

@Controller
class RouteGraphQlController(private val routes: RouteService, private val mutations: ObjectMutationService) {
  @QueryMapping
  fun route(@Argument id: String) = routes.findById(routeId(id)).valueOrThrow()

  @QueryMapping
  fun routes(@Argument filter: RouteFilterInput?, @Argument sort: RouteTableSort,
             @Argument descending: Boolean, @Argument offset: Int, @Argument limit: Int) =
    routes.search(filter?.toFilter() ?: RouteFilter("", "", ""), sort, descending, offset, limit).valueOrThrow()

  @QueryMapping
  fun routesByName(@Argument substring: String, @Argument offset: Int, @Argument limit: Int) =
    routes.findByName(substring, offset, limit).valueOrThrow()

  @QueryMapping
  fun routesByRating(@Argument rating: Double, @Argument offset: Int, @Argument limit: Int) =
    routes.findByRating(rating, offset, limit).valueOrThrow()

  @QueryMapping
  fun extremeRoute(@Argument fromId: String, @Argument toId: String, @Argument shortest: Boolean) =
    routes.findExtreme(longId(fromId), longId(toId), shortest).valueOrThrow()

  @QueryMapping
  fun routesBetween(@Argument fromId: String, @Argument toId: String, @Argument sort: RouteSortField,
                    @Argument offset: Int, @Argument limit: Int) =
    routes.findBetween(longId(fromId), longId(toId), sort, offset, limit).valueOrThrow()

  @MutationMapping
  fun createRoute(@Argument input: RouteInput) = mutations.createRoute(input.toDto())

  @MutationMapping
  fun updateRoute(@Argument id: String, @Argument input: RouteInput) = mutations.updateRoute(routeId(id), input.toDto())

  @MutationMapping
  fun deleteRoute(@Argument id: String) = routes.delete(routeId(id)).valueOrThrow()

  @MutationMapping
  fun deleteOneByRating(@Argument rating: Double) = routes.deleteOneByRating(rating).valueOrThrow()
}
