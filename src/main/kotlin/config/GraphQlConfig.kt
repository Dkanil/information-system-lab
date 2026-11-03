package config

import graphapi.GraphQlErrors
import graphapi.GraphQlHttpStatusHandler
import graphapi.Scalars
import graphql.analysis.MaxQueryComplexityInstrumentation
import graphql.analysis.MaxQueryDepthInstrumentation
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.core.io.ClassPathResource
import org.springframework.graphql.ExecutionGraphQlService
import org.springframework.graphql.data.method.annotation.support.AnnotatedControllerConfigurer
import org.springframework.graphql.execution.DefaultExecutionGraphQlService
import org.springframework.graphql.execution.GraphQlSource
import org.springframework.graphql.server.WebGraphQlHandler
import org.springframework.graphql.server.webmvc.GraphiQlHandler
import org.springframework.web.servlet.function.RouterFunction
import org.springframework.web.servlet.function.RouterFunctions
import org.springframework.web.servlet.function.ServerResponse

@Configuration(proxyBeanMethods = false)
class GraphQlConfig {
  @Bean
  fun annotatedControllerConfigurer() = AnnotatedControllerConfigurer()

  @Bean
  fun executionGraphQlService(controllers: AnnotatedControllerConfigurer): ExecutionGraphQlService {
    val source = GraphQlSource.schemaResourceBuilder()
      .schemaResources(ClassPathResource("graphql/schema.graphqls"))
      .configureRuntimeWiring(controllers)
      .configureRuntimeWiring {
        it.scalar(Scalars.long).scalar(Scalars.date)
        it.strictMode(false).scalar(Scalars.float).strictMode(true)
      }
      .exceptionResolvers(listOf(GraphQlErrors()))
      .instrumentation(listOf(MaxQueryDepthInstrumentation(20), MaxQueryComplexityInstrumentation(1000)))
      .build()
    return DefaultExecutionGraphQlService(source)
  }

  @Bean
  fun graphQlRoutes(service: ExecutionGraphQlService): RouterFunction<ServerResponse> {
    val handler = GraphQlHttpStatusHandler(WebGraphQlHandler.builder(service).build())
    val ide = GraphiQlHandler("/graphql", "", ClassPathResource("graphql/graphiql.html"))
    return RouterFunctions.route()
      .POST("/graphql", handler::handleRequest)
      .GET("/graphiql", ide::handleRequest)
      .build()
  }
}
