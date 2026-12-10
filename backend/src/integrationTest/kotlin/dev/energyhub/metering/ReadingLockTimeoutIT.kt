package dev.energyhub.metering

import dev.energyhub.PostgresTestSupport
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.test.web.server.LocalServerPort
import org.springframework.context.annotation.Import
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.test.context.DynamicPropertyRegistry
import org.springframework.test.context.DynamicPropertySource
import java.sql.Connection
import java.util.UUID
import java.util.concurrent.Executors
import java.util.concurrent.Future
import java.util.concurrent.TimeUnit

/**
 * A second database session deliberately holds an uncommitted insert, so a submission for the same key
 * must wait on PostgreSQL's lock. The configured lock_timeout (750 ms here, 2 s by default) must end the
 * wait with a retryable 503, leave no open transaction behind and keep the pool usable. The pool is
 * limited to two connections so a leaked connection would show up within a few requests.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import(FixedClockConfiguration::class)
class ReadingLockTimeoutIT {
    @LocalServerPort
    private var port: Int = 0

    @Autowired
    private lateinit var jdbc: JdbcTemplate

    private val api by lazy { ApiClient("http://127.0.0.1:$port") }
    private val executor = Executors.newCachedThreadPool()
    private val holders = mutableListOf<Connection>()

    @AfterEach
    fun cleanUp() {
        holders.forEach { runCatching { it.rollback() }.also { _ -> runCatching { it.close() } } }
        executor.shutdownNow()
    }

    private fun path(meter: UUID) = "/api/v1/meters/$meter/readings"

    /** Inserts a reading in a separate, uncommitted transaction, holding its unique-index locks. */
    private fun holdInsert(
        meter: UUID,
        readingId: UUID,
        n: Int,
    ): Connection {
        val connection = PostgresTestSupport.openConnection()
        connection.autoCommit = false
        holders += connection
        connection
            .prepareStatement(
                "INSERT INTO metering.reading (meter_id, reading_id, interval_start, interval_end, energy_wh, submitted_at) " +
                    "VALUES (?, ?, ?::timestamptz, ?::timestamptz, 1, now())",
            ).use {
                it.setObject(1, meter)
                it.setObject(2, readingId)
                it.setString(3, Payloads.start(n).toString())
                it.setString(4, Payloads.start(n + 1).toString())
                it.executeUpdate()
            }
        return connection
    }

    private fun waitingBackends(): Int =
        jdbc.queryForObject(
            "SELECT count(*) FROM pg_stat_activity WHERE wait_event_type = 'Lock' AND datname = current_database()",
            Int::class.java,
        )!!

    private fun awaitWaiter() {
        val deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(10)
        while (waitingBackends() == 0) {
            check(System.nanoTime() < deadline) { "the submission never started waiting on the held lock" }
            Thread.sleep(20)
        }
    }

    private fun openTransactionsOfTheApplication(holder: Connection): Int {
        val holderPid = (
            holder.createStatement().use { s ->
                s.executeQuery("SELECT pg_backend_pid()").use {
                    it.next()
                    it.getInt(1)
                }
            }
        )
        return jdbc.queryForObject(
            "SELECT count(*) FROM pg_stat_activity WHERE datname = current_database() AND state LIKE 'idle in transaction%' AND pid <> ?",
            Int::class.java,
            holderPid,
        )!!
    }

    private fun postAsync(
        meter: UUID,
        body: String,
    ): Future<Pair<ApiResponse, Long>> =
        executor.submit<Pair<ApiResponse, Long>> {
            val started = System.nanoTime()
            api.post(path(meter), body) to TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - started)
        }

    @Test
    fun `a submission blocked by a held lock ends with a retryable 503 within the lock timeout`() {
        val meter = jdbc.insertMeter()
        val holder = holdInsert(meter, UUID.randomUUID(), n = 40)

        val (response, millis) = postAsync(meter, Payloads.reading(n = 40)).get(15, TimeUnit.SECONDS)

        assertThat(response.status).isEqualTo(503)
        assertThat(response.contentType).startsWith("application/problem+json")
        assertThat(response.json.path("type").asString()).isEqualTo("urn:energyhub:problem:temporarily-unavailable")
        assertThat(response.headers.firstValue("retry-after").get()).isEqualTo("1")
        assertThat(response.rawBody).doesNotContain("lock", "Exception", "metering.reading", "uq_reading", "SQL", "55P03")
        assertThat(millis).isBetween(LOCK_TIMEOUT_MS - 100, LOCK_TIMEOUT_MS + 4_000)
        assertThat(openTransactionsOfTheApplication(holder)).isZero()
        assertThat(jdbc.readingCount(meter)).isZero()
    }

    @Test
    fun `retrying the identical reading after the lock is released stores it once`() {
        val meter = jdbc.insertMeter()
        val holder = holdInsert(meter, UUID.randomUUID(), n = 40)
        val body = Payloads.reading(UUID.randomUUID(), n = 40)

        assertThat(api.post(path(meter), body).status).isEqualTo(503)
        holder.rollback()

        val retry = api.post(path(meter), body)
        assertThat(retry.status).isEqualTo(201)
        assertThat(api.post(path(meter), body).status).isEqualTo(200)
        assertThat(jdbc.readingCount(meter)).isEqualTo(1)
    }

    @Test
    fun `the pool stays usable after more timeouts than it has connections`() {
        val meter = jdbc.insertMeter()
        holdInsert(meter, UUID.randomUUID(), n = 40)

        repeat(POOL_SIZE + 2) { assertThat(api.post(path(meter), Payloads.reading(n = 40)).status).isEqualTo(503) }

        // Different interval: no lock contention, so this proves connections were returned to the pool.
        assertThat(api.post(path(meter), Payloads.reading(n = 41)).status).isEqualTo(201)
        assertThat(api.get(path(meter)).status).isEqualTo(200)
    }

    @Test
    fun `a submission that waits while the holder commits is classified as a conflict, not a timeout`() {
        val meter = jdbc.insertMeter()
        val holder = holdInsert(meter, UUID.randomUUID(), n = 40)

        val waiting = postAsync(meter, Payloads.reading(UUID.randomUUID(), n = 40))
        awaitWaiter()
        holder.commit()

        val (response, _) = waiting.get(15, TimeUnit.SECONDS)
        assertThat(response.status).isEqualTo(409)
        assertThat(response.json.path("type").asString()).isEqualTo("urn:energyhub:problem:interval-conflict")
        assertThat(jdbc.readingCount(meter)).isEqualTo(1)
    }

    @Test
    fun `a submission that waits while the holder rolls back proceeds and is stored`() {
        val meter = jdbc.insertMeter()
        val holder = holdInsert(meter, UUID.randomUUID(), n = 40)

        val waiting = postAsync(meter, Payloads.reading(UUID.randomUUID(), n = 40))
        awaitWaiter()
        holder.rollback()

        val (response, _) = waiting.get(15, TimeUnit.SECONDS)
        assertThat(response.status).isEqualTo(201)
        assertThat(jdbc.readingCount(meter)).isEqualTo(1)
    }

    @Test
    fun `a reading id race on different intervals is decided by the lock holder's outcome`() {
        val meter = jdbc.insertMeter()
        val sharedId = UUID.randomUUID()
        val holder = holdInsert(meter, sharedId, n = 40)

        val waiting = postAsync(meter, Payloads.reading(sharedId, n = 41, energyWh = 7))
        awaitWaiter()
        holder.commit()

        val (response, _) = waiting.get(15, TimeUnit.SECONDS)
        assertThat(response.status).isEqualTo(409)
        assertThat(response.json.path("type").asString()).isEqualTo("urn:energyhub:problem:reading-id-conflict")
        assertThat(jdbc.readingCount(meter)).isEqualTo(1)
    }

    companion object {
        private const val LOCK_TIMEOUT_MS = 750L
        private const val POOL_SIZE = 2

        @JvmStatic
        @DynamicPropertySource
        fun database(registry: DynamicPropertyRegistry) {
            PostgresTestSupport.registerConnection(registry)
            registry.add("spring.datasource.hikari.maximum-pool-size") { POOL_SIZE }
            registry.add("spring.datasource.hikari.data-source-properties.options") {
                "-c lock_timeout=$LOCK_TIMEOUT_MS -c statement_timeout=5000"
            }
        }
    }
}
