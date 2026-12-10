package dev.energyhub.metering

import dev.energyhub.PostgresTestSupport
import dev.energyhub.metering.internal.fixtures.SyntheticMeterFixtures
import dev.energyhub.metering.internal.fixtures.SyntheticMeters
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.DefaultApplicationArguments
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.test.web.server.LocalServerPort
import org.springframework.context.ApplicationContext
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.test.context.DynamicPropertyRegistry
import org.springframework.test.context.DynamicPropertySource

/** Default configuration: no fixtures, and the published OpenAPI contract. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class DefaultConfigurationIT {
    @LocalServerPort
    private var port: Int = 0

    @Autowired
    private lateinit var context: ApplicationContext

    @Autowired
    private lateinit var jdbc: JdbcTemplate

    @Test
    fun `no migration seeds meters or readings`() {
        assertThat(jdbc.queryForObject("SELECT count(*) FROM metering.meter", Int::class.java)).isZero()
        assertThat(jdbc.queryForObject("SELECT count(*) FROM metering.reading", Int::class.java)).isZero()
    }

    @Test
    fun `the fixture loader is not part of the default application`() {
        assertThat(context.getBeansOfType(SyntheticMeterFixtures::class.java)).isEmpty()
    }

    @Test
    fun `the OpenAPI document describes the reading endpoints and every documented status`() {
        val docs = ApiClient("http://127.0.0.1:$port").get("/v3/api-docs")

        assertThat(docs.status).isEqualTo(200)
        val paths = docs.json.path("paths")
        val post = paths.path("/api/v1/meters/{meterId}/readings").path("post").path("responses")
        assertThat(post.propertyNames()).containsExactlyInAnyOrder("200", "201", "400", "404", "409", "503")
        assertThat(
            paths
                .path("/api/v1/meters/{meterId}/readings/{readingId}")
                .path("get")
                .path("responses")
                .propertyNames(),
        ).containsExactlyInAnyOrder("200", "400", "404", "503")
        assertThat(
            paths
                .path("/api/v1/meters/{meterId}/readings")
                .path("get")
                .path("responses")
                .propertyNames(),
        ).containsExactlyInAnyOrder("200", "400", "404", "503")
        val schemas =
            docs.json
                .path("components")
                .path("schemas")
                .propertyNames()
        assertThat(schemas).contains("SubmitReadingRequest", "ReadingResponse", "ReadingPageResponse")
        assertThat(schemas).doesNotContain("ReadingEntity", "MeterEntity")
        assertThat(docs.rawBody).doesNotContain("ReadingEntity", "MeterEntity")
        assertThat(
            post
                .path("201")
                .path("headers")
                .path("Location")
                .path("schema")
                .path("type")
                .asString(),
        ).isEqualTo("string")
        assertThat(
            post
                .path("503")
                .path("headers")
                .path("Retry-After")
                .path("schema")
                .path("type")
                .asString(),
        ).isEqualTo("integer")
        val problem =
            docs.json
                .path("components")
                .path("schemas")
                .path("ProblemResponse")
        assertThat(problem.path("properties").propertyNames()).contains("type", "title", "status", "detail", "errors")
        assertThat(problem.path("required").values().map { it.asString() }).doesNotContain("errors")
        assertThat(
            post
                .path("409")
                .path("content")
                .path("application/problem+json")
                .path("schema")
                .path("\$ref")
                .asString(),
        ).endsWith("/ProblemResponse")
        assertThat(
            paths
                .path("/api/v1/meters/{meterId}/readings")
                .path("get")
                .path("description")
                .asString(),
        ).contains("without a snapshot")
        val request =
            docs.json
                .path("components")
                .path("schemas")
                .path("SubmitReadingRequest")
        assertThat(request.path("required").values().map { it.asString() })
            .containsExactlyInAnyOrder("readingId", "intervalStart", "intervalEnd", "energyWh")
        assertThat(
            request
                .path("properties")
                .path("energyWh")
                .path("maximum")
                .asLong(),
        ).isEqualTo(100_000_000)
        val listParams =
            paths
                .path("/api/v1/meters/{meterId}/readings")
                .path("get")
                .path("parameters")
                .values()
        assertThat(
            listParams
                .first { it.path("name").asString() == "size" }
                .path("schema")
                .path("maximum")
                .asInt(),
        ).isEqualTo(100)
    }

    companion object {
        @JvmStatic
        @DynamicPropertySource
        fun database(registry: DynamicPropertyRegistry) {
            val db = PostgresTestSupport.newDatabase("default")
            registry.add("spring.datasource.url") { db.url }
            registry.add("spring.datasource.username") { db.user }
            registry.add("spring.datasource.password") { db.password }
        }
    }
}

@SpringBootTest(
    webEnvironment = SpringBootTest.WebEnvironment.NONE,
    properties = ["energyhub.metering.fixtures.enabled=true"],
)
class FixturesEnabledIT {
    @Autowired
    private lateinit var jdbc: JdbcTemplate

    @Autowired
    private lateinit var fixtures: SyntheticMeterFixtures

    private fun meters() = jdbc.queryForList("SELECT meter_id FROM metering.meter", java.util.UUID::class.java).toSet()

    @Test
    fun `enabling fixtures creates the stable synthetic meters and loading again is idempotent`() {
        assertThat(meters()).containsExactlyInAnyOrderElementsOf(SyntheticMeters.ALL.keys)

        fixtures.run(DefaultApplicationArguments())

        assertThat(meters()).containsExactlyInAnyOrderElementsOf(SyntheticMeters.ALL.keys)
    }

    companion object {
        @JvmStatic
        @DynamicPropertySource
        fun database(registry: DynamicPropertyRegistry) {
            val db = PostgresTestSupport.newDatabase("fixtures")
            registry.add("spring.datasource.url") { db.url }
            registry.add("spring.datasource.username") { db.user }
            registry.add("spring.datasource.password") { db.password }
        }
    }
}
