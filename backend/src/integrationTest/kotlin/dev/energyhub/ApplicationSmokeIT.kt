package dev.energyhub

import org.assertj.core.api.Assertions.assertThat
import org.flywaydb.core.Flyway
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.test.web.server.LocalServerPort
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.test.context.DynamicPropertyRegistry
import org.springframework.test.context.DynamicPropertySource
import tools.jackson.databind.json.JsonMapper
import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.time.Duration

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class ApplicationSmokeIT {
    @LocalServerPort
    private var port: Int = 0

    @Autowired
    private lateinit var jdbc: JdbcTemplate

    @Autowired
    private lateinit var flyway: Flyway

    private val http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build()

    @Test
    fun `health endpoint reports UP over real HTTP when the database is reachable`() {
        val response = get("/actuator/health")

        assertThat(response.statusCode()).isEqualTo(200)
        assertThat(JsonMapper().readTree(response.body()).path("status").asString()).isEqualTo("UP")
    }

    @Test
    fun `health endpoint does not disclose component details`() {
        val body = JsonMapper().readTree(get("/actuator/health").body())

        assertThat(body.has("components")).isFalse()
        assertThat(body.has("details")).isFalse()
    }

    @Test
    fun `readiness probe reports UP`() {
        assertThat(get("/actuator/health/readiness").statusCode()).isEqualTo(200)
    }

    @Test
    fun `actuator endpoints other than health are not exposed`() {
        assertThat(get("/actuator/env").statusCode()).isEqualTo(404)
        assertThat(get("/actuator/beans").statusCode()).isEqualTo(404)
        assertThat(get("/actuator/info").statusCode()).isEqualTo(404)
    }

    @Test
    fun `flyway applied the baseline migration and has nothing failed or pending`() {
        val info = flyway.info()

        assertThat(info.pending()).isEmpty()
        assertThat(info.all().filter { it.state.isFailed }).isEmpty()
        assertThat(info.applied().map { it.version.version }).contains("1")
    }

    @Test
    fun `the metering schema created by the baseline migration exists`() {
        val schemas =
            jdbc.queryForList(
                "SELECT schema_name FROM information_schema.schemata WHERE schema_name = 'metering'",
                String::class.java,
            )

        assertThat(schemas).containsExactly("metering")
    }

    private fun get(path: String): HttpResponse<String> =
        http.send(
            HttpRequest
                .newBuilder(URI.create("http://127.0.0.1:$port$path"))
                .timeout(Duration.ofSeconds(10))
                .GET()
                .build(),
            HttpResponse.BodyHandlers.ofString(),
        )

    companion object {
        @JvmStatic
        @DynamicPropertySource
        fun database(registry: DynamicPropertyRegistry) = PostgresTestSupport.registerConnection(registry)
    }
}
