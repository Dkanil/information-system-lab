package config

import com.nimbusds.jose.jwk.source.ImmutableSecret
import jakarta.servlet.DispatcherType
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.core.env.Environment
import org.springframework.http.HttpMethod
import org.springframework.security.config.annotation.web.builders.HttpSecurity
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity
import org.springframework.security.config.http.SessionCreationPolicy
import org.springframework.security.core.authority.SimpleGrantedAuthority
import org.springframework.security.oauth2.core.OAuth2AuthenticationException
import org.springframework.security.oauth2.jose.jws.MacAlgorithm
import org.springframework.security.oauth2.jwt.*
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken
import org.springframework.security.web.SecurityFilterChain
import service.AuthService
import javax.crypto.spec.SecretKeySpec

@Configuration(proxyBeanMethods = false)
@EnableWebSecurity
class SecurityConfig {
  @Bean
  fun jwtKey(environment: Environment): SecretKeySpec {
    val secret = environment.getRequiredProperty("JWT_SECRET").toByteArray(Charsets.UTF_8)
    require(secret.size >= 32) { "JWT_SECRET must contain at least 32 bytes" }
    return SecretKeySpec(secret, "HmacSHA256")
  }

  @Bean
  fun jwtEncoder(key: SecretKeySpec): JwtEncoder = NimbusJwtEncoder(ImmutableSecret(key))

  @Bean
  fun jwtDecoder(key: SecretKeySpec): JwtDecoder = NimbusJwtDecoder.withSecretKey(key)
    .macAlgorithm(MacAlgorithm.HS256).build().apply {
      setJwtValidator(JwtValidators.createDefaultWithIssuer("route-manager"))
    }

  @Bean
  fun securityFilterChain(http: HttpSecurity, auth: AuthService): SecurityFilterChain {
    http.csrf { it.disable() }
      .sessionManagement { it.sessionCreationPolicy(SessionCreationPolicy.STATELESS) }
      .requestCache { it.disable() }
      .authorizeHttpRequests {
        it.dispatcherTypeMatchers(DispatcherType.ASYNC).permitAll()
          .requestMatchers(HttpMethod.POST, "/api/auth/login", "/api/auth/register",
            "/api/auth/refresh", "/api/auth/logout").permitAll()
          .requestMatchers("/health", "/graphiql", "/docs").permitAll()
          .requestMatchers("/api/admin/**").hasRole("ADMIN")
          .anyRequest().authenticated()
      }
      .exceptionHandling {
        it.authenticationEntryPoint { _, response, _ ->
          response.status = 401
          response.contentType = "application/json"
          response.writer.write("{\"message\":\"Authentication required\"}")
        }
        it.accessDeniedHandler { _, response, _ ->
          response.status = 403
          response.contentType = "application/json"
          response.writer.write("{\"message\":\"Administrator role required\"}")
        }
      }
      .oauth2ResourceServer { resource ->
        resource.jwt { jwt ->
          jwt.jwtAuthenticationConverter { token ->
            val id = token.subject.toLongOrNull() ?: throw OAuth2AuthenticationException("invalid_token")
            val user = auth.findUser(id) ?: throw OAuth2AuthenticationException("invalid_token")
            JwtAuthenticationToken(token, listOf(SimpleGrantedAuthority("ROLE_${user.role}")), user.id.toString())
          }
        }
      }
    return http.build()
  }
}
