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

    /** Connection details of one database on the shared container. */
    data class Database(
        val url: String,
        val user: String,
        val password: String,
    )

    /** Creates an empty, uniquely named database so migration tests never see another test's data. */
    fun newDatabase(prefix: String): Database {
        val name = "${prefix}_${System.nanoTime()}"
        java.sql.DriverManager.getConnection(postgres.jdbcUrl, postgres.username, postgres.password).use { connection ->
            connection.createStatement().use { it.execute("CREATE DATABASE $name") }
        }
        val url = postgres.jdbcUrl.replaceAfterLast('/', name)
        return Database(url, postgres.username, postgres.password)
    }

    /** A plain JDBC connection to the database the application context uses, for tests that hold locks. */
    fun openConnection(): java.sql.Connection = java.sql.DriverManager.getConnection(postgres.jdbcUrl, postgres.username, postgres.password)

    fun registerConnection(registry: DynamicPropertyRegistry) {
        registry.add("spring.datasource.url", postgres::getJdbcUrl)
        registry.add("spring.datasource.username", postgres::getUsername)
        registry.add("spring.datasource.password", postgres::getPassword)
    }
}
