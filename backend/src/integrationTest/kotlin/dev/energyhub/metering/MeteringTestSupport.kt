package dev.energyhub.metering

import org.springframework.boot.test.context.TestConfiguration
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Primary
import org.springframework.jdbc.core.JdbcTemplate
import tools.jackson.databind.JsonNode
import tools.jackson.databind.json.JsonMapper
import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpHeaders
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.ZoneOffset
import java.util.UUID

/** The API tests' clock. Deliberately has nanoseconds: PostgreSQL keeps only microseconds. */
val TEST_NOW: Instant = Instant.parse("2026-12-10T12:00:00.123456789Z")

@TestConfiguration(proxyBeanMethods = false)
class FixedClockConfiguration {
    @Bean
    @Primary
    fun fixedClock(): Clock = Clock.fixed(TEST_NOW, ZoneOffset.UTC)
}

/** One HTTP response with the body parsed as JSON when there is one. */
class ApiResponse(
    val status: Int,
    val headers: HttpHeaders,
    val rawBody: String,
) {
    val json: JsonNode by lazy { JsonMapper().readTree(rawBody) }
    val contentType: String get() = headers.firstValue("content-type").orElse("")
}

class ApiClient(
    private val baseUrl: String,
) {
    // Finite deadlines: a regression that blocks a request must fail the test, not hang the build.
    private val http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build()

    fun get(path: String): ApiResponse = send(HttpRequest.newBuilder(URI.create(baseUrl + path)).GET())

    fun post(
        path: String,
        body: String,
        contentType: String = "application/json",
    ): ApiResponse =
        send(
            HttpRequest
                .newBuilder(URI.create(baseUrl + path))
                .header("Content-Type", contentType)
                .POST(HttpRequest.BodyPublishers.ofString(body)),
        )

    private fun send(request: HttpRequest.Builder): ApiResponse {
        val response = http.send(request.timeout(Duration.ofSeconds(20)).build(), HttpResponse.BodyHandlers.ofString())
        return ApiResponse(response.statusCode(), response.headers(), response.body())
    }
}

/** Builds submission JSON; interval n is the n-th quarter-hour of 2026-12-01 (UTC). */
object Payloads {
    private val day = Instant.parse("2026-12-01T00:00:00Z")

    fun start(n: Int): Instant = day.plusSeconds(900L * n)

    fun reading(
        readingId: UUID = UUID.randomUUID(),
        n: Int = 40,
        energyWh: Long = 250,
    ): String = """{"readingId":"$readingId","intervalStart":"${start(n)}","intervalEnd":"${start(n + 1)}","energyWh":$energyWh}"""
}

fun JdbcTemplate.insertMeter(
    meterId: UUID = UUID.randomUUID(),
    customerReference: String = "TEST-CUSTOMER",
): UUID {
    update("INSERT INTO metering.meter (meter_id, customer_reference) VALUES (?, ?)", meterId, customerReference)
    return meterId
}

fun JdbcTemplate.readingCount(meterId: UUID): Int =
    queryForObject("SELECT count(*) FROM metering.reading WHERE meter_id = ?", Int::class.java, meterId)!!
