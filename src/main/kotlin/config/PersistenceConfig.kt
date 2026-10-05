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
import org.springframework.jdbc.datasource.DriverManagerDataSource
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
  @Bean
  fun dataSource(environment: Environment): DataSource = DriverManagerDataSource().apply {
    setDriverClassName("org.postgresql.Driver")
    url = environment.getProperty("database.url", "jdbc:postgresql://pg:5432/studs")
    username = environment.getRequiredProperty("database.username")
    password = environment.getRequiredProperty("database.password")
  }

  @Bean
  fun liquibase(dataSource: DataSource): SpringLiquibase = SpringLiquibase().apply {
    this.dataSource = dataSource
    changeLog = "classpath:db/changelog.yaml"
  }

  @Bean
  @DependsOn("liquibase")
  fun entityManagerFactory(dataSource: DataSource): LocalContainerEntityManagerFactoryBean =
    LocalContainerEntityManagerFactoryBean().apply {
      this.dataSource = dataSource
      setPackagesToScan(RouteEntity::class.java.packageName)
      jpaVendorAdapter = EclipseLinkJpaVendorAdapter()
      setJpaPropertyMap(mapOf(
        "eclipselink.weaving" to "false",
        "eclipselink.cache.shared.default" to "false",
        "eclipselink.ddl-generation" to "none"
      ))
    }

  @Bean
  fun entityManager(entityManagerFactory: EntityManagerFactory): EntityManager =
    SharedEntityManagerCreator.createSharedEntityManager(entityManagerFactory)

  @Bean
  fun transactionManager(entityManagerFactory: EntityManagerFactory): PlatformTransactionManager =
    JpaTransactionManager(entityManagerFactory)
}
