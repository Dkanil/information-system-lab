package config

import com.fasterxml.jackson.databind.DeserializationFeature
import com.fasterxml.jackson.databind.SerializationFeature
import com.fasterxml.jackson.databind.JsonMappingException
import domain.Coordinates
import domain.Location
import domain.Route
import dto.CoordinatesDto
import dto.LocationDto
import dto.Page
import org.mockito.kotlin.*
import org.springframework.http.converter.HttpMessageConverter
import org.springframework.http.converter.json.MappingJackson2HttpMessageConverter
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistration
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry
import org.springframework.web.servlet.config.annotation.ViewControllerRegistration
import org.springframework.web.servlet.config.annotation.ViewControllerRegistry
import kotlin.test.*

class WebConfigTest {
  private val config = WebConfig()

  @Test fun `API documentation and Swagger assets are served from the classpath`() {
    val registry = mock<ResourceHandlerRegistry>()
    val documents = mock<ResourceHandlerRegistration>()
    val assets = mock<ResourceHandlerRegistration>()
    whenever(registry.addResourceHandler("/docs/**")).thenReturn(documents)
    whenever(registry.addResourceHandler("/docs/assets/**")).thenReturn(assets)

    config.addResourceHandlers(registry)

    verify(documents).addResourceLocations("classpath:/openapi/")
    verify(assets).addResourceLocations("classpath:/META-INF/resources/webjars/swagger-ui/5.33.2/")
  }

  @Test fun `documentation entry redirects to Swagger UI`() {
    val registry = mock<ViewControllerRegistry>()
    val registration = mock<ViewControllerRegistration>()
    whenever(registry.addViewController("/docs")).thenReturn(registration)

    config.addViewControllers(registry)

    verify(registration).setViewName("redirect:/docs/index.html")
  }

  @Test fun `mapper registers long and date serialization and strict numeric input`() {
    val longValue = Long.MAX_VALUE
    val date = java.time.LocalDate.of(2026, 10, 20)

    val mapper = config.objectMapper()
    val serializedLong = mapper.writeValueAsString(longValue)
    val serializedDate = mapper.writeValueAsString(date)

    assertEquals("\"9223372036854775807\"", serializedLong)
    assertEquals("\"2026-10-20\"", serializedDate)
    assertTrue(mapper.isEnabled(DeserializationFeature.FAIL_ON_NULL_FOR_PRIMITIVES))
    assertFalse(mapper.isEnabled(DeserializationFeature.ACCEPT_FLOAT_AS_INT))
    assertFalse(mapper.isEnabled(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS))
  }

  @Test fun `all Jackson converters receive the configured mapper`() {
    val first = mock<MappingJackson2HttpMessageConverter>()
    val second = mock<MappingJackson2HttpMessageConverter>()
    val other = mock<HttpMessageConverter<*>>()
    val converters = mutableListOf<HttpMessageConverter<*>>(first, other, second)
    val mappers = argumentCaptor<com.fasterxml.jackson.databind.ObjectMapper>()

    config.extendMessageConverters(converters)

    verify(first).objectMapper = mappers.capture()
    verify(second).objectMapper = mappers.capture()
    mappers.allValues.forEach { assertTrue(it.isEnabled(DeserializationFeature.FAIL_ON_NULL_FOR_PRIMITIVES)) }
    verifyNoInteractions(other)
  }

  @Test fun `API pages serialize complete routes with exact long values and ISO dates`() {
    val date = java.time.LocalDate.of(2026, 10, 20)
    val route = Route(7, "Route", Coordinates(Long.MAX_VALUE, 1.5, 2.5), date,
      Location(2, Long.MIN_VALUE, 3.5f, Long.MAX_VALUE, null), Location(3, 4, 5.5f, 6, "Destination"), 42.5, 8.5)
    val page = Page(listOf(route), 10, 20, true)
    val expected = """{"items":[{"id":7,"name":"Route","coordinates":{"id":"9223372036854775807","x":1.5,"y":2.5},"creationDate":"2026-10-20","from":{"id":"2","x":"-9223372036854775808","y":3.5,"z":"9223372036854775807","name":null},"to":{"id":"3","x":"4","y":5.5,"z":"6","name":"Destination"},"distance":42.5,"rating":8.5}],"offset":10,"limit":20,"hasNext":true}"""

    val mapper = config.objectMapper()
    val result = mapper.readTree(mapper.writeValueAsString(page))

    assertEquals(mapper.readTree(expected), result)
  }

  @Test fun `JSON null cannot silently become a primitive zero`() {
    val input = """{"x":null,"y":2.5}"""
    val mapper = config.objectMapper()

    val error = assertFailsWith<JsonMappingException> { mapper.readValue(input, CoordinatesDto::class.java) }

    assertTrue(error.path.any { it.fieldName == "x" })
  }

  @Test fun `fractional JSON values cannot silently truncate a long field`() {
    val input = """{"x":1.5,"y":2.5,"z":3,"name":null}"""
    val mapper = config.objectMapper()

    val error = assertFailsWith<JsonMappingException> { mapper.readValue(input, LocationDto::class.java) }

    assertTrue(error.path.any { it.fieldName == "x" })
  }

  @Test fun `empty converter list is accepted`() {
    val converters = mutableListOf<HttpMessageConverter<*>>()

    config.extendMessageConverters(converters)

    assertTrue(converters.isEmpty())
  }
}
