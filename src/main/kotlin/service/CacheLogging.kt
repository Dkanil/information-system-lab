package service

import cache.CoordinateCache
import org.aspectj.lang.annotation.AfterReturning
import org.aspectj.lang.annotation.Aspect
import org.springframework.core.env.Environment
import org.springframework.stereotype.Component
import java.util.logging.Logger

@Aspect
@Component
class CacheLogging(private val cache: CoordinateCache, env: Environment) {
  @Volatile var enabled = env.getProperty("CACHE_LOG_STATS", "false").toBooleanStrict()
  private val logger = Logger.getLogger(javaClass.name)

  @AfterReturning("execution(* repository.JpaCoordinatesRepository.findById(..))")
  fun report() {
    if (enabled) logger.info(cache.summary())
  }
}
