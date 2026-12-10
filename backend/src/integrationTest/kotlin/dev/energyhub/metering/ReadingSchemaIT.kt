package dev.energyhub.metering

import dev.energyhub.PostgresTestSupport
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.flywaydb.core.Flyway
import org.junit.jupiter.api.Test
import org.springframework.dao.DataIntegrityViolationException
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.jdbc.datasource.DriverManagerDataSource
import java.sql.Timestamp
import java.time.Instant
import java.util.UUID

/** Exercises V2 directly with SQL, bypassing the application, on throw-away databases. */
class ReadingSchemaIT {
    private fun migrated(target: String? = null): JdbcTemplate {
        val db = PostgresTestSupport.newDatabase("schema")
        val ds = DriverManagerDataSource(db.url, db.user, db.password)
        Flyway
            .configure()
            .dataSource(ds)
            .also { if (target != null) it.target(target) }
            .load()
            .migrate()
        return JdbcTemplate(ds)
    }

    private fun JdbcTemplate.insertReading(
        meter: UUID,
        readingId: UUID = UUID.randomUUID(),
        start: String = "2026-12-01T10:00:00Z",
        end: String = "2026-12-01T10:15:00Z",
        energy: Long = 100,
    ) = update(
        "INSERT INTO metering.reading (meter_id, reading_id, interval_start, interval_end, energy_wh, submitted_at) VALUES (?, ?, ?::timestamptz, ?::timestamptz, ?, now())",
        meter,
        readingId,
        start,
        end,
        energy,
    )

    private fun violated(
        constraint: String,
        block: () -> Unit,
    ) {
        assertThatThrownBy(block)
            .isInstanceOf(DataIntegrityViolationException::class.java)
            .hasMessageContaining(constraint)
    }

    @Test
    fun `a clean database migrates to the current version`() {
        val jdbc = migrated()

        val versions =
            jdbc.queryForList(
                "SELECT version FROM flyway_schema_history WHERE success ORDER BY installed_rank",
                String::class.java,
            )
        assertThat(versions).containsExactly("1", "2")
    }

    @Test
    fun `a database at V1 upgrades to V2 without losing the baseline`() {
        val db = PostgresTestSupport.newDatabase("upgrade")
        val ds = DriverManagerDataSource(db.url, db.user, db.password)
        Flyway
            .configure()
            .dataSource(ds)
            .target("1")
            .load()
            .migrate()
        val jdbc = JdbcTemplate(ds)
        assertThat(
            jdbc.queryForObject("SELECT count(*) FROM information_schema.tables WHERE table_schema = 'metering'", Int::class.java),
        ).isZero()

        val result =
            Flyway
                .configure()
                .dataSource(ds)
                .load()
                .migrate()

        assertThat(result.migrationsExecuted).isEqualTo(1)
        assertThat(
            jdbc.queryForObject("SELECT count(*) FROM information_schema.tables WHERE table_schema = 'metering'", Int::class.java),
        ).isEqualTo(2)
    }

    @Test
    fun `reading id is unique per meter but may repeat across meters`() {
        val jdbc = migrated()
        val a = jdbc.insertMeter()
        val b = jdbc.insertMeter()
        val id = UUID.randomUUID()
        jdbc.insertReading(a, id)

        violated("uq_reading_meter_reading_id") { jdbc.insertReading(a, id, "2026-12-01T10:15:00Z", "2026-12-01T10:30:00Z") }
        jdbc.insertReading(b, id)
    }

    @Test
    fun `interval start is unique per meter but may repeat across meters`() {
        val jdbc = migrated()
        val a = jdbc.insertMeter()
        val b = jdbc.insertMeter()
        jdbc.insertReading(a)

        violated("uq_reading_meter_interval_start") { jdbc.insertReading(a) }
        jdbc.insertReading(b)
    }

    @Test
    fun `a reading needs an existing meter`() {
        val jdbc = migrated()

        violated("fk_reading_meter") { jdbc.insertReading(UUID.randomUUID()) }
    }

    @Test
    fun `energy outside the range is rejected by the database`() {
        val jdbc = migrated()
        val m = jdbc.insertMeter()

        violated("ck_reading_energy_wh_range") { jdbc.insertReading(m, energy = -1) }
        violated("ck_reading_energy_wh_range") { jdbc.insertReading(m, energy = 100_000_001) }
        jdbc.insertReading(m, energy = 100_000_000)
    }

    @Test
    fun `misaligned or wrongly sized intervals are rejected by the database`() {
        val jdbc = migrated()
        val m = jdbc.insertMeter()

        violated("ck_reading_interval_quarter_hour") { jdbc.insertReading(m, start = "2026-12-01T10:07:00Z", end = "2026-12-01T10:22:00Z") }
        violated(
            "ck_reading_interval_quarter_hour",
        ) { jdbc.insertReading(m, start = "2026-12-01T10:00:00.5Z", end = "2026-12-01T10:15:00.5Z") }
        violated("ck_reading_interval_length") { jdbc.insertReading(m, end = "2026-12-01T10:30:00Z") }
        violated("ck_reading_interval_start_floor") { jdbc.insertReading(m, start = "1999-12-31T23:45:00Z", end = "2000-01-01T00:00:00Z") }
    }

    @Test
    fun `the quarter-hour rule is judged in UTC even under a session zone that is not a quarter-hour multiple`() {
        val jdbc = migrated()
        val m = jdbc.insertMeter()
        val ds = jdbc.dataSource!!

        ds.connection.use { c ->
            c.createStatement().use { it.execute("SET TIME ZONE INTERVAL '+00:07' HOUR TO MINUTE") }
            val insert =
                c.prepareStatement(
                    "INSERT INTO metering.reading (meter_id, reading_id, interval_start, interval_end, energy_wh, submitted_at) VALUES (?, ?, ?, ?, 1, now())",
                )
            // The session zone is UTC+00:07, so 10:00Z reads as 10:07 locally. A check based on local minutes would
            // reject this aligned UTC instant; the epoch-based check must accept it.
            insert.setObject(1, m)
            insert.setObject(2, UUID.randomUUID())
            insert.setTimestamp(3, Timestamp.from(Instant.parse("2026-12-01T10:00:00Z")))
            insert.setTimestamp(4, Timestamp.from(Instant.parse("2026-12-01T10:15:00Z")))
            assertThat(insert.executeUpdate()).isEqualTo(1)
            // 10:07Z reads as 10:14 locally, still not aligned in UTC, and must be rejected.
            insert.setObject(2, UUID.randomUUID())
            insert.setTimestamp(3, Timestamp.from(Instant.parse("2026-12-01T10:07:00Z")))
            insert.setTimestamp(4, Timestamp.from(Instant.parse("2026-12-01T10:22:00Z")))
            assertThatThrownBy { insert.executeUpdate() }.hasMessageContaining("ck_reading_interval_quarter_hour")
        }
        assertThat(jdbc.readingCount(m)).isEqualTo(1)
    }

    @Test
    fun `a meter with readings cannot be deleted`() {
        val jdbc = migrated()
        val m = jdbc.insertMeter()
        jdbc.insertReading(m)

        violated("fk_reading_meter") { jdbc.update("DELETE FROM metering.meter WHERE meter_id = ?", m) }
    }
}
