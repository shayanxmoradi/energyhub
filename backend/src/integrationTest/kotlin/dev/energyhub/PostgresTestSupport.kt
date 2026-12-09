package dev.energyhub

import org.springframework.test.context.DynamicPropertyRegistry
import org.testcontainers.postgresql.PostgreSQLContainer
import org.testcontainers.utility.DockerImageName

/**
 * One PostgreSQL container per test JVM, started lazily. The image is the one declared in
 * compose.yaml (passed in by Gradle), so tests run against what developers run locally.
 * Ryuk removes the container when the JVM exits.
 */
object PostgresTestSupport {
    private val postgres: PostgreSQLContainer by lazy {
        val image =
            checkNotNull(System.getProperty("energyhub.postgres.image")) {
                "System property energyhub.postgres.image is set by the Gradle integrationTest task"
            }
        PostgreSQLContainer(DockerImageName.parse(image).asCompatibleSubstituteFor("postgres"))
            .also { it.start() }
    }

    fun registerConnection(registry: DynamicPropertyRegistry) {
        registry.add("spring.datasource.url", postgres::getJdbcUrl)
        registry.add("spring.datasource.username", postgres::getUsername)
        registry.add("spring.datasource.password", postgres::getPassword)
    }
}
