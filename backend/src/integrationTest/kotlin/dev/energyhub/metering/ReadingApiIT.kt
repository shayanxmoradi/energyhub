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

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import(FixedClockConfiguration::class)
class ReadingApiIT {
    @LocalServerPort
    private var port: Int = 0

    @Autowired
    private lateinit var jdbc: JdbcTemplate

    private val api by lazy { ApiClient("http://127.0.0.1:$port") }

    private fun readingsPath(meterId: UUID) = "/api/v1/meters/$meterId/readings"

    private fun assertProblem(
        response: ApiResponse,
        status: Int,
        typeSlug: String,
    ) {
        assertThat(response.status).isEqualTo(status)
        assertThat(response.contentType).startsWith("application/problem+json")
        assertThat(response.json.path("type").asString()).isEqualTo("urn:energyhub:problem:$typeSlug")
        assertThat(response.json.path("status").asInt()).isEqualTo(status)
        // No internals: no stack trace, SQL, constraint or class names.
        assertThat(
            response.rawBody,
        ).doesNotContain("Exception", "metering.reading", "uq_reading", "org.springframework", "SELECT", "INSERT")
    }

    @Test
    fun `a valid reading is stored, returned with 201 and a Location, and can be read back`() {
        val meter = jdbc.insertMeter()
        val readingId = UUID.randomUUID()

        val created = api.post(readingsPath(meter), Payloads.reading(readingId, n = 40, energyWh = 250))

        assertThat(created.status).isEqualTo(201)
        assertThat(created.headers.firstValue("location").get()).isEqualTo("${readingsPath(meter)}/$readingId")
        assertThat(created.json.path("readingId").asString()).isEqualTo(readingId.toString())
        assertThat(created.json.path("meterId").asString()).isEqualTo(meter.toString())
        assertThat(created.json.path("intervalStart").asString()).isEqualTo("2026-12-01T10:00:00Z")
        assertThat(created.json.path("intervalEnd").asString()).isEqualTo("2026-12-01T10:15:00Z")
        assertThat(created.json.path("energyWh").asLong()).isEqualTo(250)
        assertThat(created.json.path("submittedAt").asString()).isEqualTo("2026-12-10T12:00:00.123456Z")

        val fetched = api.get("${readingsPath(meter)}/$readingId")
        assertThat(fetched.status).isEqualTo(200)
        assertThat(fetched.json).isEqualTo(created.json)
        assertThat(jdbc.readingCount(meter)).isEqualTo(1)
    }

    @Test
    fun `an identical replay returns 200 with the existing reading and writes nothing`() {
        val meter = jdbc.insertMeter()
        val payload = Payloads.reading(n = 41)
        val first = api.post(readingsPath(meter), payload)
        val rowBefore = jdbc.queryForMap("SELECT * FROM metering.reading WHERE meter_id = ?", meter)

        val replay = api.post(readingsPath(meter), payload)

        assertThat(first.status).isEqualTo(201)
        assertThat(replay.status).isEqualTo(200)
        assertThat(replay.json).isEqualTo(first.json)
        assertThat(jdbc.readingCount(meter)).isEqualTo(1)
        assertThat(jdbc.queryForMap("SELECT * FROM metering.reading WHERE meter_id = ?", meter)).isEqualTo(rowBefore)
    }

    @Test
    fun `a replay with the same instant written in another offset is still a replay`() {
        val meter = jdbc.insertMeter()
        val readingId = UUID.randomUUID()
        api.post(readingsPath(meter), Payloads.reading(readingId, n = 40))

        val replay =
            api.post(
                readingsPath(meter),
                """{"readingId":"$readingId","intervalStart":"2026-12-01T11:00:00+01:00","intervalEnd":"2026-12-01T11:15:00+01:00","energyWh":250}""",
            )

        assertThat(replay.status).isEqualTo(200)
        assertThat(jdbc.readingCount(meter)).isEqualTo(1)
    }

    @Test
    fun `reusing a reading id with different data is a 409 and changes nothing`() {
        val meter = jdbc.insertMeter()
        val readingId = UUID.randomUUID()
        api.post(readingsPath(meter), Payloads.reading(readingId, n = 40, energyWh = 250))

        val differentEnergy = api.post(readingsPath(meter), Payloads.reading(readingId, n = 40, energyWh = 251))
        val differentInterval = api.post(readingsPath(meter), Payloads.reading(readingId, n = 42, energyWh = 250))

        assertProblem(differentEnergy, 409, "reading-id-conflict")
        assertProblem(differentInterval, 409, "reading-id-conflict")
        assertThat(jdbc.readingCount(meter)).isEqualTo(1)
        assertThat(jdbc.queryForObject("SELECT energy_wh FROM metering.reading WHERE meter_id = ?", Long::class.java, meter)).isEqualTo(250)
    }

    @Test
    fun `a different reading id for an interval that already has a reading is a 409`() {
        val meter = jdbc.insertMeter()
        api.post(readingsPath(meter), Payloads.reading(n = 40, energyWh = 250))

        val other = api.post(readingsPath(meter), Payloads.reading(UUID.randomUUID(), n = 40, energyWh = 250))

        assertProblem(other, 409, "interval-conflict")
        assertThat(jdbc.readingCount(meter)).isEqualTo(1)
    }

    @Test
    fun `the same reading id and interval may exist on different meters`() {
        val first = jdbc.insertMeter()
        val second = jdbc.insertMeter()
        val readingId = UUID.randomUUID()

        assertThat(api.post(readingsPath(first), Payloads.reading(readingId, n = 40)).status).isEqualTo(201)
        assertThat(api.post(readingsPath(second), Payloads.reading(readingId, n = 40)).status).isEqualTo(201)
    }

    @Test
    fun `an unknown meter is a 404 and is never created`() {
        val unknown = UUID.randomUUID()

        val response = api.post(readingsPath(unknown), Payloads.reading())

        assertProblem(response, 404, "meter-not-found")
        assertThat(jdbc.queryForObject("SELECT count(*) FROM metering.meter WHERE meter_id = ?", Int::class.java, unknown)).isZero()
        assertThat(jdbc.readingCount(unknown)).isZero()
    }

    @Test
    fun `an unknown meter takes precedence over an invalid body`() {
        val response = api.post(readingsPath(UUID.randomUUID()), """{"readingId":"nope"}""")

        assertProblem(response, 404, "meter-not-found")
    }

    @Test
    fun `reading lookups distinguish an unknown meter from an unknown reading`() {
        val meter = jdbc.insertMeter()

        assertProblem(api.get("${readingsPath(meter)}/${UUID.randomUUID()}"), 404, "reading-not-found")
        assertProblem(api.get("${readingsPath(UUID.randomUUID())}/${UUID.randomUUID()}"), 404, "meter-not-found")
        assertProblem(api.get(readingsPath(UUID.randomUUID())), 404, "meter-not-found")
    }

    @Test
    fun `a reading belongs to its meter and cannot be fetched through another meter`() {
        val owner = jdbc.insertMeter()
        val other = jdbc.insertMeter()
        val readingId = UUID.randomUUID()
        api.post(readingsPath(owner), Payloads.reading(readingId))

        assertProblem(api.get("${readingsPath(other)}/$readingId"), 404, "reading-not-found")
    }

    @Test
    fun `invalid values are rejected with field level errors and nothing is stored`() {
        val meter = jdbc.insertMeter()
        val bad =
            """{"readingId":"not-a-uuid","intervalStart":"2026-12-01T10:07:00Z","intervalEnd":"2026-12-01T10:30:00Z","energyWh":-5}"""

        val response = api.post(readingsPath(meter), bad)

        assertProblem(response, 400, "validation-failed")
        val errors =
            response.json
                .path("errors")
                .values()
                .map { it.path("field").asString() to it.path("code").asString() }
        assertThat(errors).containsAll(
            listOf(
                "readingId" to "INVALID_UUID",
                "intervalStart" to "NOT_QUARTER_HOUR_ALIGNED",
                "energyWh" to "OUT_OF_RANGE",
            ),
        )
        assertThat(jdbc.readingCount(meter)).isZero()
    }

    @Test
    fun `a malformed path id is a 400`() {
        val response = api.post("/api/v1/meters/not-a-uuid/readings", Payloads.reading())

        assertThat(response.status).isEqualTo(400)
        assertThat(response.contentType).startsWith("application/problem+json")
    }

    @Test
    fun `non canonical UUIDs in the path are a 400 for every endpoint`() {
        listOf("1-1-1-1-1", "00000000000040008000000000000001").forEach {
            assertThat(api.get("/api/v1/meters/$it/readings").status).describedAs(it).isEqualTo(400)
            assertThat(api.get("/api/v1/meters/${UUID.randomUUID()}/readings/$it").status).describedAs(it).isEqualTo(400)
        }
    }

    @Test
    fun `invalid paging on an unknown meter reports the unknown meter first`() {
        assertProblem(api.get("${readingsPath(UUID.randomUUID())}?size=0"), 404, "meter-not-found")
    }

    @Test
    fun `extreme range bounds are a 400, not a database error`() {
        val meter = jdbc.insertMeter()

        listOf("from=%2B999999999-01-01T00:00:00Z", "to=%2B999999999-01-01T00:00:00Z", "from=-999999999-01-01T00:00:00Z").forEach {
            val response = api.get("${readingsPath(meter)}?$it")
            assertThat(response.status).describedAs(it).isEqualTo(400)
            assertThat(response.json.path("type").asString()).isEqualTo("urn:energyhub:problem:validation-failed")
        }
    }

    @Test
    fun `numbers that are not integers are rejected instead of being truncated or coerced`() {
        val meter = jdbc.insertMeter()
        val id = UUID.randomUUID()

        fun body(energy: String) =
            """{"readingId":"$id","intervalStart":"2026-12-01T10:00:00Z","intervalEnd":"2026-12-01T10:15:00Z","energyWh":$energy}"""

        listOf("1.5", "\"5\"", "99999999999999999999", "true", "null", "[]").forEach {
            val response = api.post(readingsPath(meter), body(it))
            assertThat(response.status).describedAs("energyWh=$it").isEqualTo(400)
            assertThat(response.contentType).startsWith("application/problem+json")
        }
        assertThat(jdbc.readingCount(meter)).isZero()
    }

    @Test
    fun `an empty, non JSON or wrongly typed body is a 400, and a non JSON content type is a 415`() {
        val meter = jdbc.insertMeter()

        assertProblem(api.post(readingsPath(meter), ""), 400, "malformed-request")
        assertProblem(api.post(readingsPath(meter), "{not json"), 400, "malformed-request")
        assertThat(api.post(readingsPath(meter), "x", "text/plain").status).isEqualTo(415)
    }

    @Test
    fun `history is paginated in interval order regardless of submission order`() {
        val meter = jdbc.insertMeter()
        val ids = (0 until 5).map { UUID.randomUUID() }
        listOf(3, 0, 4, 1, 2).forEach { n -> api.post(readingsPath(meter), Payloads.reading(ids[n], n = n + 10, energyWh = 100L + n)) }

        val first = api.get("${readingsPath(meter)}?size=2&page=0")
        val second = api.get("${readingsPath(meter)}?size=2&page=1")
        val third = api.get("${readingsPath(meter)}?size=2&page=2")

        fun energies(r: ApiResponse) =
            r.json
                .path("items")
                .values()
                .map { it.path("energyWh").asLong() }
        assertThat(energies(first)).containsExactly(100L, 101L)
        assertThat(energies(second)).containsExactly(102L, 103L)
        assertThat(energies(third)).containsExactly(104L)
        assertThat(first.json.path("totalItems").asLong()).isEqualTo(5)
        assertThat(first.json.path("totalPages").asInt()).isEqualTo(3)
        assertThat(api.get("${readingsPath(meter)}?size=2&page=3").json.path("items")).isEmpty()
    }

    @Test
    fun `history can be restricted to a range and other meters never appear`() {
        val meter = jdbc.insertMeter()
        val other = jdbc.insertMeter()
        (0 until 4).forEach { n -> api.post(readingsPath(meter), Payloads.reading(n = 20 + n, energyWh = n.toLong())) }
        api.post(readingsPath(other), Payloads.reading(n = 20, energyWh = 999))

        val ranged = api.get("${readingsPath(meter)}?from=${Payloads.start(21)}&to=${Payloads.start(23)}")

        assertThat(
            ranged.json
                .path("items")
                .values()
                .map { it.path("energyWh").asLong() },
        ).containsExactly(1L, 2L)
        assertThat(
            api
                .get(readingsPath(meter))
                .json
                .path("totalItems")
                .asLong(),
        ).isEqualTo(4)
    }

    @Test
    fun `an earlier reading arriving between two page requests shifts later pages, which is documented behaviour`() {
        val meter = jdbc.insertMeter()
        listOf(41, 42, 43).forEach { api.post(readingsPath(meter), Payloads.reading(n = it)) }

        val firstPage =
            api
                .get(
                    "${readingsPath(meter)}?page=0&size=2",
                ).json
                .path("items")
                .values()
                .map { it.path("intervalStart").asString() }
        api.post(readingsPath(meter), Payloads.reading(n = 40))
        val secondPage =
            api
                .get(
                    "${readingsPath(meter)}?page=1&size=2",
                ).json
                .path("items")
                .values()
                .map { it.path("intervalStart").asString() }

        // Offset pagination has no snapshot: 10:15 is returned twice because 10:00 arrived in between.
        assertThat(firstPage).containsExactly("2026-12-01T10:15:00Z", "2026-12-01T10:30:00Z")
        assertThat(secondPage).containsExactly("2026-12-01T10:30:00Z", "2026-12-01T10:45:00Z")
    }

    @Test
    fun `paging and range parameters are bounded`() {
        val meter = jdbc.insertMeter()
        val path = readingsPath(meter)

        listOf(
            "size=0",
            "size=101",
            "size=-1",
            "page=-1",
            "size=abc",
            "from=tomorrow",
            "from=2026-12-02T00:00:00Z&to=2026-12-01T00:00:00Z",
            "from=2026-01-01T00:00:00Z&to=2026-12-01T00:00:00Z",
        ).forEach {
            val response = api.get("$path?$it")
            assertThat(response.status).describedAs(it).isEqualTo(400)
            assertThat(response.contentType).startsWith("application/problem+json")
        }
        assertThat(api.get("$path?size=100").status).isEqualTo(200)
    }

    @Test
    fun `responses never expose persistence details`() {
        val meter = jdbc.insertMeter()
        val created = api.post(readingsPath(meter), Payloads.reading())

        assertThat(created.json.propertyNames().toList()).containsExactlyInAnyOrder(
            "meterId",
            "readingId",
            "intervalStart",
            "intervalEnd",
            "energyWh",
            "submittedAt",
        )
    }

    companion object {
        @JvmStatic
        @DynamicPropertySource
        fun database(registry: DynamicPropertyRegistry) = PostgresTestSupport.registerConnection(registry)
    }
}
