package config

import entity.RouteEntity
import jakarta.persistence.EntityManagerFactory
import jakarta.persistence.EntityManager
import liquibase.integration.spring.SpringLiquibase
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.ComponentScan
import org.springframework.context.annotation.Configuration
import org.springframework.context.annotation.DependsOn
import org.springframework.core.env.Environment
import org.apache.commons.dbcp2.BasicDataSource
import java.time.Duration
import cache.CoordinateCache
import org.springframework.orm.jpa.JpaTransactionManager
import org.springframework.orm.jpa.LocalContainerEntityManagerFactoryBean
import org.springframework.orm.jpa.SharedEntityManagerCreator
import org.springframework.orm.jpa.vendor.EclipseLinkJpaVendorAdapter
import org.springframework.transaction.PlatformTransactionManager
import org.springframework.transaction.annotation.EnableTransactionManagement
import repository.RouteRepository
import javax.sql.DataSource

@Configuration(proxyBeanMethods = false)
@EnableTransactionManagement
@ComponentScan(basePackageClasses = [RouteRepository::class])
class PersistenceConfig {
  @Bean(destroyMethod = "close")
  fun dataSource(environment: Environment): BasicDataSource = BasicDataSource().apply {
    initialSize = environment.getProperty("DB_POOL_INITIAL", "1").toInt()
    maxTotal = environment.getProperty("DB_POOL_MAX", "8").toInt()
    maxIdle = environment.getProperty("DB_POOL_IDLE", "4").toInt()
    setMaxWait(Duration.ofMillis(environment.getProperty("DB_POOL_WAIT_MS", "5000").toLong()))
    setMaxConn(Duration.ofSeconds(environment.getProperty("DB_POOL_LIFETIME_S", "1800").toLong()))
    setDurationBetweenEvictionRuns(
      Duration.ofSeconds(environment.getProperty("DB_POOL_EVICTION_INTERVAL_S", "30").toLong())
    )
    setMinEvictableIdle(Duration.ofSeconds(environment.getProperty("DB_POOL_MIN_EVICTABLE_IDLE_S", "300").toLong()))
    driverClassName = "org.postgresql.Driver"
    url = environment.getRequiredProperty("database.url")
    username = environment.getRequiredProperty("database.username")
    password = environment.getRequiredProperty("database.password")
  }

  @Bean
  fun liquibase(dataSource: DataSource): SpringLiquibase = SpringLiquibase().apply {
    this.dataSource = dataSource
    changeLog = "classpath:db/changelog.yaml"
  }

  @Bean
  fun coordinateCache(environment: Environment) = CoordinateCache(environment)

  @Bean
  @DependsOn("liquibase")
  fun entityManagerFactory(
    dataSource: DataSource,
    coordinateCache: CoordinateCache
  ): LocalContainerEntityManagerFactoryBean =
    LocalContainerEntityManagerFactoryBean().apply {
      this.dataSource = dataSource
      setPackagesToScan(RouteEntity::class.java.packageName)
      jpaVendorAdapter = EclipseLinkJpaVendorAdapter()
      setJpaPropertyMap(
        mapOf(
          "lab.coordinates.cache" to coordinateCache,
          "eclipselink.cache.shared.CoordinatesEntity" to "true",
          "eclipselink.weaving" to "false",
          "eclipselink.cache.shared.default" to "false",
          "eclipselink.ddl-generation" to "none"
        )
      )
    }

  @Bean
  fun entityManager(entityManagerFactory: EntityManagerFactory): EntityManager =
    SharedEntityManagerCreator.createSharedEntityManager(entityManagerFactory)

  @Bean
  fun transactionManager(entityManagerFactory: EntityManagerFactory): PlatformTransactionManager =
    JpaTransactionManager(entityManagerFactory)
}
