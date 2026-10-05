plugins {
  kotlin("jvm") version "2.3.21"
  kotlin("plugin.jpa") version "2.3.21"
}

group = "org.example"
version = "1.0"

repositories {
  mavenCentral()
}

dependencies {
  implementation("org.springframework:spring-context:6.2.19")
  implementation("org.springframework:spring-tx:6.2.19")
  implementation("org.springframework:spring-orm:6.2.19")
  implementation("org.springframework:spring-webmvc:6.2.19")

  implementation("jakarta.persistence:jakarta.persistence-api:3.1.0")

  implementation("org.eclipse.persistence:org.eclipse.persistence.jpa:4.0.8")

  implementation("org.postgresql:postgresql:42.7.12")

  implementation("org.liquibase:liquibase-core:4.33.0")

  implementation("com.fasterxml.jackson.module:jackson-module-kotlin:2.22.3")

  implementation("org.jetbrains.kotlin:kotlin-reflect")

  testImplementation(kotlin("test-junit5"))
  testRuntimeOnly("org.junit.jupiter:junit-jupiter-engine:5.10.1")
  testRuntimeOnly("org.junit.platform:junit-platform-launcher:1.10.1")
  testImplementation("org.springframework:spring-test:6.2.19")
}

kotlin {
  jvmToolchain(17)
}

tasks.test {
  useJUnitPlatform()
  inputs.property("testDatabaseUrl", providers.environmentVariable("LAB_TEST_DATABASE_URL").orElse(""))
}
