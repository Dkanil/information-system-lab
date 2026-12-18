plugins {
  kotlin("jvm") version "2.3.21"
  kotlin("plugin.jpa") version "2.3.21"
  kotlin("plugin.spring") version "2.3.21"
  id("com.gradleup.shadow") version "9.6.1"
  application
  jacoco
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
  implementation("org.springframework.graphql:spring-graphql:1.4.6")

  implementation("org.springframework.security:spring-security-config:6.5.10")
  implementation("org.springframework.security:spring-security-web:6.5.10")
  implementation("org.springframework.security:spring-security-oauth2-resource-server:6.5.10")
  implementation("org.springframework.security:spring-security-oauth2-jose:6.5.10")

  implementation("jakarta.persistence:jakarta.persistence-api:3.1.0")

  implementation("org.eclipse.persistence:org.eclipse.persistence.jpa:4.0.8")

  implementation("org.apache.commons:commons-dbcp2:2.13.0")
  implementation("org.ehcache:ehcache:3.10.8") {
    exclude(group = "org.glassfish.jaxb", module = "jaxb-runtime")
  }
  implementation("org.aspectj:aspectjweaver:1.9.22.1")
  implementation("io.minio:minio:8.5.17")

  implementation("org.postgresql:postgresql:42.7.12")

  implementation("org.liquibase:liquibase-core:4.33.0")

  implementation("com.opencsv:opencsv:5.11.2")
  implementation("com.fasterxml.jackson.module:jackson-module-kotlin:2.22.3")

  implementation("org.jetbrains.kotlin:kotlin-reflect")
  implementation("com.fasterxml.jackson.datatype:jackson-datatype-jsr310:2.22.3")
  implementation("org.apache.tomcat.embed:tomcat-embed-core:10.1.60")
  testImplementation("org.mockito.kotlin:mockito-kotlin:5.4.0")

  testImplementation(kotlin("test-junit5"))
  testRuntimeOnly("org.junit.jupiter:junit-jupiter-engine:5.10.1")
  testRuntimeOnly("org.junit.platform:junit-platform-launcher:1.10.1")
}

kotlin {
  jvmToolchain(17)
}

tasks.test {
  useJUnitPlatform()
  finalizedBy(tasks.jacocoTestReport)
}

jacoco {
  toolVersion = "0.8.15"
}

val unitCoverageClasses = sourceSets.main.map {
  it.output.classesDirs.asFileTree.matching {
    exclude("org/example/MainKt*.class")
  }
}

tasks.jacocoTestReport {
  dependsOn(tasks.test)
  classDirectories.setFrom(unitCoverageClasses)
  reports {
    html.required = true
    xml.required = true
  }
}

tasks.jacocoTestCoverageVerification {
  dependsOn(tasks.test)
  classDirectories.setFrom(unitCoverageClasses)
  violationRules {
    rule {
      limit {
        counter = "LINE"
        minimum = "1.0".toBigDecimal()
      }
      limit {
        counter = "BRANCH"
        minimum = "1.0".toBigDecimal()
      }
    }
  }
}

tasks.check {
  dependsOn(tasks.jacocoTestCoverageVerification)
}

application {
  mainClass.set("org.example.MainKt")
}

tasks.withType<Jar>().configureEach {
  exclude("static/**")
}

tasks.shadowJar {
  mergeServiceFiles()
  append("META-INF/spring.handlers")
  append("META-INF/spring.schemas")
  append("META-INF/spring.tooling")
  filesMatching(listOf(
    "META-INF/services/**",
    "META-INF/*.kotlin_module",
    "META-INF/spring.handlers",
    "META-INF/spring.schemas",
    "META-INF/spring.tooling"
  )) {
    duplicatesStrategy = DuplicatesStrategy.INCLUDE
  }
  exclude("META-INF/*.SF", "META-INF/*.RSA", "META-INF/*.DSA", "META-INF/INDEX.LIST")
}

tasks.assemble {
  dependsOn(tasks.shadowJar)
}
