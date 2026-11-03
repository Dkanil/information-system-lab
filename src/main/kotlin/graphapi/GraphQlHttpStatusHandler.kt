package graphapi

import org.springframework.graphql.server.WebGraphQlHandler
import org.springframework.graphql.server.WebGraphQlResponse
import org.springframework.graphql.server.webmvc.GraphQlHttpHandler
import org.springframework.http.HttpStatus
import org.springframework.http.MediaType

class GraphQlHttpStatusHandler(handler: WebGraphQlHandler) : GraphQlHttpHandler(handler) {
  override fun selectResponseStatus(response: WebGraphQlResponse, responseMediaType: MediaType): HttpStatus {
    val error = response.errors.firstOrNull() ?: return HttpStatus.OK
    return when (error.extensions["code"]) {
      "VALIDATION" -> HttpStatus.BAD_REQUEST
      "UNAUTHORIZED" -> HttpStatus.UNAUTHORIZED
      "FORBIDDEN" -> HttpStatus.FORBIDDEN
      "NOT_FOUND" -> HttpStatus.NOT_FOUND
      "CONFLICT" -> HttpStatus.CONFLICT
      "INTERNAL" -> HttpStatus.INTERNAL_SERVER_ERROR
      "UNAVAILABLE" -> HttpStatus.SERVICE_UNAVAILABLE
      else -> if (response.executionResult.isDataPresent) HttpStatus.INTERNAL_SERVER_ERROR else HttpStatus.BAD_REQUEST
    }
  }
}
