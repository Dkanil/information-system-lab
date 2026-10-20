package config

import jakarta.persistence.EntityManager
import jakarta.persistence.EntityManagerFactory
import liquibase.integration.spring.SpringLiquibase
import org.mockito.Mockito.mockConstruction
import org.mockito.Mockito.mockStatic
import org.mockito.kotlin.*
import org.springframework.core.env.Environment
import org.springframework.jdbc.datasource.DriverManagerDataSource
import org.springframework.orm.jpa.JpaTransactionManager
import org.springframework.orm.jpa.LocalContainerEntityManagerFactoryBean
import org.springframework.orm.jpa.SharedEntityManagerCreator
import org.springframework.orm.jpa.vendor.EclipseLinkJpaVendorAdapter
import javax.sql.DataSource
import kotlin.test.*

class PersistenceConfigTest {
  private val config = PersistenceConfig()

  @Test fun `data source receives required settings without opening a connection`() {
    val environment = mock<Environment>()
    whenever(environment.getRequiredProperty("database.url")).thenReturn("jdbc:postgresql://example/lab")
    whenever(environment.getRequiredProperty("database.username")).thenReturn("test-user")
    whenever(environment.getRequiredProperty("database.password")).thenReturn("test-password")
    mockConstruction(DriverManagerDataSource::class.java).use { construction ->

      val result = config.dataSource(environment)

      assertSame(construction.constructed().single(), result)
      val source = result as DriverManagerDataSource
      verify(source).setDriverClassName("org.postgresql.Driver")
      verify(source).url = "jdbc:postgresql://example/lab"
      verify(source).username = "test-user"
      verify(source).password = "test-password"
      verify(source, never()).connection
    }
  }

  @Test fun `missing database configuration fails instead of using invented defaults`() {
    val environment = mock<Environment>()
    val failure = IllegalStateException("Required property is missing")
    whenever(environment.getRequiredProperty("database.url")).thenThrow(failure)
    mockConstruction(DriverManagerDataSource::class.java).use {

      val error = assertFailsWith<IllegalStateException> { config.dataSource(environment) }

      assertSame(failure, error)
    }
  }

  @Test fun `Liquibase receives data source and changelog without running migrations`() {
    val source = mock<DataSource>()
    mockConstruction(SpringLiquibase::class.java).use { construction ->

      val result = config.liquibase(source)

      assertSame(construction.constructed().single(), result)
      verify(result).dataSource = source
      verify(result).changeLog = "classpath:db/changelog.yaml"
      verify(result, never()).afterPropertiesSet()
      verifyNoInteractions(source)
    }
  }

  @Test fun `entity manager factory uses EclipseLink and disables automatic DDL`() {
    val source = mock<DataSource>()
    mockConstruction(EclipseLinkJpaVendorAdapter::class.java).use { adapters ->
      mockConstruction(LocalContainerEntityManagerFactoryBean::class.java).use { factories ->

        val result = config.entityManagerFactory(source)

        assertSame(factories.constructed().single(), result)
        verify(result).dataSource = source
        verify(result).setPackagesToScan("entity")
        verify(result).jpaVendorAdapter = adapters.constructed().single()
        verify(result).setJpaPropertyMap(mapOf(
          "eclipselink.weaving" to "false",
          "eclipselink.cache.shared.default" to "false",
          "eclipselink.ddl-generation" to "none"
        ))
        verify(result, never()).afterPropertiesSet()
        verifyNoInteractions(source)
      }
    }
  }

  @Test fun `entity manager is the shared transactional proxy`() {
    val factory = mock<EntityManagerFactory>()
    val manager = mock<EntityManager>()
    mockStatic(SharedEntityManagerCreator::class.java).use { creator ->
      creator.`when`<EntityManager> { SharedEntityManagerCreator.createSharedEntityManager(factory) }.thenReturn(manager)

      val result = config.entityManager(factory)

      assertSame(manager, result)
      creator.verify { SharedEntityManagerCreator.createSharedEntityManager(factory) }
      verifyNoInteractions(factory, manager)
    }
  }

  @Test fun `transaction manager is constructed for the supplied factory`() {
    val factory = mock<EntityManagerFactory>()
    val arguments = mutableListOf<Any?>()
    mockConstruction(JpaTransactionManager::class.java) { _, context -> arguments.addAll(context.arguments()) }.use { construction ->

      val result = config.transactionManager(factory)

      assertSame(construction.constructed().single(), result)
      assertSame(factory, arguments.single())
      verifyNoInteractions(factory)
    }
  }
}
