package dev.energyhub.metering

import dev.energyhub.PostgresTestSupport
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.test.web.server.LocalServerPort
import org.springframework.context.annotation.Import
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.test.context.DynamicPropertyRegistry
import org.springframework.test.context.DynamicPropertySource
import java.util.UUID
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

/** Real HTTP requests released at the same moment against real PostgreSQL. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import(FixedClockConfiguration::class)
class ReadingConcurrencyIT {
    @LocalServerPort
    private var port: Int = 0

    @Autowired
    private lateinit var jdbc: JdbcTemplate

    private val api by lazy { ApiClient("http://127.0.0.1:$port") }

    private fun fireTogether(
        bodies: List<String>,
        meter: UUID,
    ): List<ApiResponse> {
        val start = CountDownLatch(1)
        val pool = Executors.newFixedThreadPool(bodies.size)
        try {
            val futures =
                bodies.map { body ->
                    pool.submit<ApiResponse> {
                        start.await()
                        api.post("/api/v1/meters/$meter/readings", body)
                    }
                }
            start.countDown()
            return futures.map { it.get(30, TimeUnit.SECONDS) }
        } finally {
            pool.shutdownNow()
        }
    }

    @Test
    fun `identical concurrent submissions create exactly one row`() {
        val meter = jdbc.insertMeter()
        val body = Payloads.reading(UUID.randomUUID(), n = 40)

        val responses = fireTogether(List(16) { body }, meter)

        assertThat(responses.count { it.status == 201 }).isEqualTo(1)
        assertThat(responses.count { it.status == 200 }).isEqualTo(15)
        assertThat(responses.map { it.json.path("readingId").asString() }.toSet()).hasSize(1)
        assertThat(responses.map { it.json.path("submittedAt").asString() }.toSet()).hasSize(1)
        assertThat(jdbc.readingCount(meter)).isEqualTo(1)
    }

    @Test
    fun `concurrent submissions reusing a reading id for different intervals produce one winner`() {
        val meter = jdbc.insertMeter()
        val id = UUID.randomUUID()

        // Distinct intervals: only the (meter, reading id) key can arbitrate this race.
        val responses = fireTogether((0 until 8).map { Payloads.reading(id, n = 40 + it, energyWh = 100L + it) }, meter)

        assertThat(responses.count { it.status == 201 }).isEqualTo(1)
        assertThat(responses.count { it.status == 409 }).isEqualTo(7)
        assertThat(responses.filter { it.status == 409 }.map { it.json.path("type").asString() }.toSet())
            .containsExactly("urn:energyhub:problem:reading-id-conflict")
        assertThat(jdbc.readingCount(meter)).isEqualTo(1)
    }

    @Test
    fun `concurrent submissions for one interval with different reading ids produce one winner`() {
        val meter = jdbc.insertMeter()

        val responses = fireTogether(List(8) { Payloads.reading(UUID.randomUUID(), n = 40) }, meter)

        assertThat(responses.count { it.status == 201 }).isEqualTo(1)
        assertThat(responses.count { it.status == 409 }).isEqualTo(7)
        assertThat(responses.filter { it.status == 409 }.map { it.json.path("type").asString() }.toSet())
            .containsExactly("urn:energyhub:problem:interval-conflict")
        assertThat(jdbc.readingCount(meter)).isEqualTo(1)
    }

    @Test
    fun `concurrent submissions for different intervals all succeed`() {
        val meter = jdbc.insertMeter()

        val responses = fireTogether((0 until 8).map { Payloads.reading(UUID.randomUUID(), n = 40 + it) }, meter)

        assertThat(responses.map { it.status }).containsOnly(201)
        assertThat(jdbc.readingCount(meter)).isEqualTo(8)
    }

    companion object {
        @JvmStatic
        @DynamicPropertySource
        fun database(registry: DynamicPropertyRegistry) = PostgresTestSupport.registerConnection(registry)
    }
}
