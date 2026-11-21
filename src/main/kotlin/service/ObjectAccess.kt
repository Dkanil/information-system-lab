package service

import org.springframework.http.HttpStatus
import org.springframework.security.core.context.SecurityContextHolder
import org.springframework.stereotype.Component
import org.springframework.web.server.ResponseStatusException

@Component
class ObjectAccess {
  val userId: Long
    get() = authentication().name.toLong()

  val isAdmin: Boolean
    get() = authentication().authorities.any { it.authority == "ROLE_ADMIN" }

  fun canAccess(ownerId: Long?): Boolean = isAdmin || ownerId == userId

  fun ownerFilter(alias: String): String = if (isAdmin) "1 = 1" else "$alias.ownerId = $userId"

  // The ID comes exclusively from the server-validated authentication.
  private fun authentication() = SecurityContextHolder.getContext().authentication
    ?.takeIf { it.isAuthenticated && it.name.toLongOrNull() != null }
    ?: throw ResponseStatusException(HttpStatus.UNAUTHORIZED, "Authentication required")
}
