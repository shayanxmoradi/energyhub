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
import java.net.URLEncoder
import java.util.UUID

/**
 * Range filters compare accepted nanosecond bounds with microsecond values stored by PostgreSQL.
 * The stored interval starts are 10:00, 10:15, 10:30 and 10:45 on 2026-12-01 (UTC); every expectation
 * is the mathematically exact result of `from <= intervalStart < to`.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import(FixedClockConfiguration::class)
class ReadingRangeIT {
    @LocalServerPort
    private var port: Int = 0

    @Autowired
    private lateinit var jdbc: JdbcTemplate

    private val api by lazy { ApiClient("http://127.0.0.1:$port") }

    private fun seededMeter(): UUID {
        val meter = jdbc.insertMeter()
        (40..43).forEach { api.post("/api/v1/meters/$meter/readings", Payloads.reading(n = it)) }
        return meter
    }

    private fun starts(
        meter: UUID,
        from: String? = null,
        to: String? = null,
        extra: String = "",
    ): List<String> {
        val query =
            listOfNotNull(
                from?.let { "from=" + URLEncoder.encode(it, Charsets.UTF_8) },
                to?.let { "to=" + URLEncoder.encode(it, Charsets.UTF_8) },
                extra.ifEmpty { null },
            ).joinToString("&")
        val response = api.get("/api/v1/meters/$meter/readings?$query")
        assertThat(response.status).describedAs(response.rawBody).isEqualTo(200)
        return response.json
            .path("items")
            .values()
            .map { it.path("intervalStart").asString().substring(11, 16) }
    }

    @Test
    fun `an exact lower bound is inclusive`() {
        assertThat(starts(seededMeter(), from = "2026-12-01T10:15:00Z")).containsExactly("10:15", "10:30", "10:45")
    }

    @Test
    fun `an exact upper bound is exclusive`() {
        assertThat(starts(seededMeter(), to = "2026-12-01T10:30:00Z")).containsExactly("10:00", "10:15")
    }

    @Test
    fun `a lower bound one nanosecond after a stored start excludes it`() {
        assertThat(starts(seededMeter(), from = "2026-12-01T10:15:00.000000001Z")).containsExactly("10:30", "10:45")
    }

    @Test
    fun `a lower bound one nanosecond before a stored start includes it`() {
        assertThat(starts(seededMeter(), from = "2026-12-01T10:14:59.999999999Z")).containsExactly("10:15", "10:30", "10:45")
    }

    @Test
    fun `an upper bound one nanosecond after a stored start includes it`() {
        assertThat(starts(seededMeter(), to = "2026-12-01T10:15:00.000000001Z")).containsExactly("10:00", "10:15")
    }

    @Test
    fun `an upper bound one nanosecond before a stored start excludes it`() {
        assertThat(starts(seededMeter(), to = "2026-12-01T10:14:59.999999999Z")).containsExactly("10:00")
    }

    @Test
    fun `bounds between two microseconds follow the exact comparison`() {
        val meter = seededMeter()
        // 10:15:00.0000004 lies strictly between the stored 10:15:00.000000 and the next microsecond.
        assertThat(starts(meter, from = "2026-12-01T10:15:00.0000004Z")).containsExactly("10:30", "10:45")
        assertThat(starts(meter, to = "2026-12-01T10:15:00.0000004Z")).containsExactly("10:00", "10:15")
        assertThat(starts(meter, from = "2026-12-01T10:15:00.0000006Z")).containsExactly("10:30", "10:45")
    }

    @Test
    fun `a range holding no representable instant is empty, not an error`() {
        val meter = seededMeter()
        assertThat(starts(meter, from = "2026-12-01T10:15:00.0000001Z", to = "2026-12-01T10:15:00.0000005Z")).isEmpty()
        assertThat(starts(meter, from = "2026-12-01T10:15:00.000000001Z", to = "2026-12-01T10:15:00.000000002Z")).isEmpty()
    }

    @Test
    fun `a range of one microsecond around a stored start contains exactly that start`() {
        assertThat(starts(seededMeter(), from = "2026-12-01T10:15:00Z", to = "2026-12-01T10:15:00.000001Z"))
            .containsExactly("10:15")
    }

    @Test
    fun `equivalent offsets give identical results`() {
        val meter = seededMeter()
        val utc = starts(meter, from = "2026-12-01T10:15:00.000000001Z", to = "2026-12-01T10:45:00.000000001Z")
        val berlin = starts(meter, from = "2026-12-01T11:15:00.000000001+01:00", to = "2026-12-01T11:45:00.000000001+01:00")
        val shifted = starts(meter, from = "2026-12-01T21:15:00.000000001+11:00", to = "2026-12-01T21:45:00.000000001+11:00")
        assertThat(utc).containsExactly("10:30", "10:45")
        assertThat(berlin).isEqualTo(utc)
        assertThat(shifted).isEqualTo(utc)
    }

    @Test
    fun `the supported window limits are accepted and nothing outside the data is returned`() {
        val meter = seededMeter()
        assertThat(starts(meter, from = "2000-01-01T00:00:00Z", to = "2000-01-02T00:00:00Z")).isEmpty()
        assertThat(starts(meter, from = "9999-12-31T00:00:00Z")).isEmpty()
        assertThat(starts(meter, to = "9999-12-31T00:00:00Z")).hasSize(4)
        assertThat(starts(meter, from = "2000-01-01T00:00:00Z")).hasSize(4)
    }

    @Test
    fun `pages of a nanosecond filtered range partition the matching rows`() {
        val meter = seededMeter()
        val from = "2026-12-01T10:00:00.000000001Z"
        val first = starts(meter, from = from, extra = "page=0&size=2")
        val second = starts(meter, from = from, extra = "page=1&size=2")
        assertThat(first).containsExactly("10:15", "10:30")
        assertThat(second).containsExactly("10:45")
        val total =
            api
                .get("/api/v1/meters/$meter/readings?from=${URLEncoder.encode(from, Charsets.UTF_8)}&size=2")
                .json
                .path("totalItems")
                .asLong()
        assertThat(total).isEqualTo(3)
    }

    companion object {
        @JvmStatic
        @DynamicPropertySource
        fun database(registry: DynamicPropertyRegistry) = PostgresTestSupport.registerConnection(registry)
    }
}
