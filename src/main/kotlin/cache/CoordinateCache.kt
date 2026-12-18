package cache

import org.ehcache.config.builders.CacheConfigurationBuilder
import org.ehcache.config.builders.CacheManagerBuilder
import org.ehcache.config.builders.ExpiryPolicyBuilder
import org.ehcache.config.builders.ResourcePoolsBuilder
import org.ehcache.core.internal.statistics.DefaultStatisticsService
import org.springframework.core.env.Environment
import java.time.Duration

class CoordinateCache(env: Environment) : AutoCloseable {
  private val statistics = DefaultStatisticsService()
  private val manager = CacheManagerBuilder.newCacheManagerBuilder()
    .using(statistics)
    .withCache(
      "coordinates", CacheConfigurationBuilder.newCacheConfigurationBuilder(
        Any::class.java, Any::class.java,
        ResourcePoolsBuilder.heap(env.getProperty("CACHE_HEAP_ENTRIES", "512").toLong())
      ).withExpiry(
        ExpiryPolicyBuilder.timeToLiveExpiration(
          Duration.ofSeconds(env.getProperty("CACHE_TTL_S", "300").toLong())
        )
      )
    )
    .build(true)

  val entries = manager.getCache("coordinates", Any::class.java, Any::class.java)

  fun summary(): String = statistics.getCacheStatistics("coordinates").let {
    "region=coordinates hits=${it.cacheHits} misses=${it.cacheMisses}"
  }

  override fun close() = manager.close()
}
