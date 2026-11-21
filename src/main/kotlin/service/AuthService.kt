package service

import jakarta.persistence.EntityManager
import org.example.domain.UserRole
import org.springframework.context.event.ContextRefreshedEvent
import org.springframework.context.event.EventListener
import org.springframework.core.env.Environment
import org.springframework.http.HttpStatus
import org.springframework.security.oauth2.jose.jws.MacAlgorithm
import org.springframework.security.oauth2.jwt.*
import org.springframework.stereotype.Service
import org.springframework.transaction.support.TransactionTemplate
import org.springframework.transaction.PlatformTransactionManager
import org.springframework.web.server.ResponseStatusException
import java.security.MessageDigest
import java.security.SecureRandom
import java.time.Instant
import java.util.Base64

data class AuthUser(val id: Long, val username: String, val role: UserRole)
data class AuthTokens(val accessToken: String, val user: AuthUser, val refreshToken: String)

@Service
class AuthService(
  private val entityManager: EntityManager,
  transactionManager: PlatformTransactionManager,
  private val encoder: JwtEncoder,
  private val environment: Environment
) {
  private val transaction = TransactionTemplate(transactionManager)
  private val random = SecureRandom()

  @EventListener(ContextRefreshedEvent::class)
  fun initializeAdmin() {
    val username = environment.getProperty("ADMIN_USERNAME") ?: return
    val password = environment.getRequiredProperty("ADMIN_PASSWORD")
    validateCredentials(username, password)
    transaction.executeWithoutResult {
      val salt = randomToken()
      entityManager.createNativeQuery(
        """INSERT INTO app_user(username, password_hash, password_salt, role)
        VALUES (?1, ?2, ?3, 'ADMIN') ON CONFLICT (username) DO NOTHING"""
      )
        .setParameter(1, username).setParameter(2, passwordHash(password, salt))
        .setParameter(3, salt).executeUpdate()
      val role = entityManager.createNativeQuery("SELECT role FROM app_user WHERE username = ?1")
        .setParameter(1, username).singleResult
      check(role == "ADMIN") { "ADMIN_USERNAME belongs to an existing USER. Choose another username." }
    }
  }

  fun register(username: String, password: String): AuthTokens {
    validateCredentials(username, password)
    return transaction.execute {
      val salt = randomToken()
      val ids = entityManager.createNativeQuery(
        """INSERT INTO app_user(username, password_hash, password_salt, role)
        VALUES (?1, ?2, ?3, 'USER') ON CONFLICT (username) DO NOTHING RETURNING id"""
      )
        .setParameter(1, username).setParameter(2, passwordHash(password, salt))
        .setParameter(3, salt).resultList
      if (ids.isEmpty()) throw ResponseStatusException(HttpStatus.CONFLICT, "Username is already taken")
      issueTokens(AuthUser((ids.first() as Number).toLong(), username, UserRole.USER))
    }!!
  }

  fun login(username: String, password: String): AuthTokens {
    validateCredentials(username, password)
    return transaction.execute {
      val rows = entityManager.createNativeQuery(
        "SELECT id, username, role, password_hash, password_salt FROM app_user WHERE username = ?1"
      ).setParameter(1, username).resultList
      val row = rows.firstOrNull() as? Array<*>

      val actual = passwordHash(password, row?.get(4) as? String ?: "unknown-user")
      val expected = row?.get(3) as? String ?: ""
      if (!MessageDigest.isEqual(actual.toByteArray(), expected.toByteArray()) || row == null) {
        throw ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid username or password")
      }
      issueTokens(user(row))
    }!!
  }

  fun refresh(token: String?): AuthTokens = transaction.execute {
    if (token.isNullOrBlank()) throw ResponseStatusException(HttpStatus.UNAUTHORIZED, "Refresh token required")

    val ids = entityManager.createNativeQuery(
      """DELETE FROM refresh_session
      WHERE token_hash = ?1 AND expires_at > CURRENT_TIMESTAMP RETURNING user_id"""
    )
      .setParameter(1, hash(token)).resultList
    val id = (ids.firstOrNull() as? Number)?.toLong()
      ?: throw ResponseStatusException(HttpStatus.UNAUTHORIZED, "Refresh token expired or revoked")
    issueTokens(findUserInTransaction(id) ?: throw ResponseStatusException(HttpStatus.UNAUTHORIZED))
  }!!

  fun logout(token: String?) {
    if (token.isNullOrBlank()) return
    transaction.executeWithoutResult {
      entityManager.createNativeQuery("DELETE FROM refresh_session WHERE token_hash = ?1")
        .setParameter(1, hash(token)).executeUpdate()
    }
  }

  fun findUser(id: Long): AuthUser? = transaction.execute { findUserInTransaction(id) }

  fun listUsers(offset: Int, limit: Int): List<AuthUser> {
    if (offset < 0 || limit !in 1..101) throw ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid page")
    return transaction.execute {
      entityManager.createNativeQuery("SELECT id, username, role FROM app_user ORDER BY id")
        .setFirstResult(offset).setMaxResults(limit).resultList.map { user(it as Array<*>) }
    }!!
  }

  private fun findUserInTransaction(id: Long): AuthUser? = entityManager.createNativeQuery(
    "SELECT id, username, role FROM app_user WHERE id = ?1"
  ).setParameter(1, id).resultList.firstOrNull()?.let { user(it as Array<*>) }

  private fun user(row: Array<*>) =
    AuthUser((row[0] as Number).toLong(), row[1] as String, UserRole.valueOf(row[2] as String))

  private fun issueTokens(user: AuthUser): AuthTokens {
    val now = Instant.now()
    val claims = JwtClaimsSet.builder().issuer("route-manager").subject(user.id.toString())
      .issuedAt(now).expiresAt(now.plusSeconds(900)).claim("role", user.role.name).build()
    val access =
      encoder.encode(JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(), claims)).tokenValue
    val refresh = randomToken()
    entityManager.createNativeQuery("DELETE FROM refresh_session WHERE expires_at <= CURRENT_TIMESTAMP").executeUpdate()
    entityManager.createNativeQuery(
      """INSERT INTO refresh_session(token_hash, user_id, expires_at)
      VALUES (?1, ?2, CURRENT_TIMESTAMP + INTERVAL '7 days')"""
    )
      .setParameter(1, hash(refresh)).setParameter(2, user.id).executeUpdate()
    return AuthTokens(access, user, refresh)
  }

  private fun validateCredentials(username: String, password: String) {
    if (!username.matches(Regex("[A-Za-z0-9_.-]{3,64}"))) {
      throw ResponseStatusException(
        HttpStatus.BAD_REQUEST,
        "Username must contain 3–64 letters, digits, dots, underscores or hyphens"
      )
    }
    if (password.length !in 8..256) {
      throw ResponseStatusException(HttpStatus.BAD_REQUEST, "Password must contain 8–256 characters")
    }
  }

  private fun randomToken(): String {
    val bytes = ByteArray(32)
    random.nextBytes(bytes)
    return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes)
  }

  private fun passwordHash(password: String, salt: String) = hash("$salt:$password")
  private fun hash(value: String): String = MessageDigest.getInstance("SHA-256")
    .digest(value.toByteArray(Charsets.UTF_8)).joinToString("") { "%02x".format(it) }
}
