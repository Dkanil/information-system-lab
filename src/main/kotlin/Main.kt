package org.example

import config.WebConfig
import org.apache.catalina.startup.Tomcat
import org.springframework.web.context.support.AnnotationConfigWebApplicationContext
import org.springframework.web.servlet.DispatcherServlet
import java.nio.file.Files
import java.util.logging.ConsoleHandler
import java.util.logging.Logger

fun main() {
  configureLogging()
  val tomcat = Tomcat()
  tomcat.setBaseDir(Files.createTempDirectory("route-server-").toString())
  tomcat.setPort(System.getenv("BACKEND_PORT")?.toInt() ?: 8080)
  tomcat.connector
  val context = tomcat.addContext("", Files.createTempDirectory("route-web-").toString())
  context.parentClassLoader = Thread.currentThread().contextClassLoader
  val spring = AnnotationConfigWebApplicationContext()
  spring.register(WebConfig::class.java)
  val dispatcher = Tomcat.addServlet(context, "dispatcher", DispatcherServlet(spring))
  dispatcher.loadOnStartup = 1
  dispatcher.isAsyncSupported = true
  context.addServletMappingDecoded("/", "dispatcher", false)
  Runtime.getRuntime().addShutdownHook(Thread { tomcat.stop(); tomcat.destroy() })
  tomcat.start()
  check(context.state.isAvailable && spring.isActive) { "Application startup failed" }
  Logger.getLogger("org.example.Main").info("Lab application started on port ${tomcat.connector.localPort}")
  tomcat.server.await()
}

private fun configureLogging() {
  val logger = Logger.getLogger("")
  logger.handlers.filterIsInstance<ConsoleHandler>().forEach { logger.removeHandler(it) }
  logger.addHandler(object : ConsoleHandler() {
    init {
      setOutputStream(System.out)
    }
  })
}
