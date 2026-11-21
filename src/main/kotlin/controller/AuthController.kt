package controller

import jakarta.servlet.http.HttpServletRequest
import org.springframework.core.env.Environment
import org.springframework.http.HttpHeaders
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseCookie
import org.springframework.http.ResponseEntity
import org.springframework.security.core.Authentication
import org.springframework.web.bind.annotation.*
import org.springframework.web.server.ResponseStatusException
import service.AuthService
import service.AuthTokens
import service.AuthUser
import java.time.Duration

data class Credentials(val username: String, val password: String)
data class AuthResponse(val accessToken: String, val user: AuthUser)

@RestController
@RequestMapping("/api/auth")
class AuthController(private val auth: AuthService, private val environment: Environment) {
  @PostMapping("/register")
  fun register(@RequestBody input: Credentials, request: HttpServletRequest): ResponseEntity<AuthResponse> {
    checkBrowserRequest(request)
    return response(auth.register(input.username, input.password))
  }

  @PostMapping("/login")
  fun login(@RequestBody input: Credentials, request: HttpServletRequest): ResponseEntity<AuthResponse> {
    checkBrowserRequest(request)
    return response(auth.login(input.username, input.password))
  }

  @PostMapping("/refresh")
  fun refresh(@CookieValue(name = "refresh_token", required = false) token: String?, request: HttpServletRequest): ResponseEntity<AuthResponse> {
    checkBrowserRequest(request)
    return response(auth.refresh(token))
  }

  @PostMapping("/logout")
  fun logout(@CookieValue(name = "refresh_token", required = false) token: String?, request: HttpServletRequest): ResponseEntity<Void> {
    checkBrowserRequest(request)
    auth.logout(token)
    return ResponseEntity.noContent().header(HttpHeaders.SET_COOKIE, cookie("", Duration.ZERO)).build()
  }

  @GetMapping("/me")
  fun me(authentication: Authentication): AuthUser = auth.findUser(authentication.name.toLong())
    ?: throw ResponseStatusException(HttpStatus.UNAUTHORIZED)

  private fun response(tokens: AuthTokens): ResponseEntity<AuthResponse> = ResponseEntity.ok()
    .header(HttpHeaders.CACHE_CONTROL, "no-store")
    .header(HttpHeaders.SET_COOKIE, cookie(tokens.refreshToken, Duration.ofDays(7)))
    .body(AuthResponse(tokens.accessToken, tokens.user))

  private fun cookie(value: String, duration: Duration) = ResponseCookie.from("refresh_token", value)
    .httpOnly(true).secure(environment.getProperty("AUTH_COOKIE_SECURE", Boolean::class.java, false))
    .sameSite("Strict").path("/api/auth").maxAge(duration).build().toString()

  private fun checkBrowserRequest(request: HttpServletRequest) {
    if (request.getHeader("X-Requested-With") != "RouteManager") {
      throw ResponseStatusException(HttpStatus.FORBIDDEN, "X-Requested-With: RouteManager header required")
    }
  }
}

@RestController
@RequestMapping("/api/admin")
class AdminController(private val auth: AuthService) {
  @GetMapping("/users")
  fun users(@RequestParam(defaultValue = "0") offset: Int, @RequestParam(defaultValue = "20") limit: Int) =
    auth.listUsers(offset, limit)
}
