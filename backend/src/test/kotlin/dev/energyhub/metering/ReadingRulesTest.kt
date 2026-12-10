package dev.energyhub.metering

import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.junit.jupiter.api.Test
import java.time.Duration
import java.time.Instant
import java.util.UUID

class ReadingRulesTest {
    private val meterId = UUID.fromString("00000000-0000-4000-8000-000000000001")
    private val now = Instant.parse("2026-12-10T12:00:00Z")
    private val validInput =
        ReadingInput(
            readingId = "0b1c9d2e-5f4a-4d3b-8a7c-6e5f4d3c2b1a",
            intervalStart = "2026-12-01T10:00:00Z",
            intervalEnd = "2026-12-01T10:15:00Z",
            energyWh = 250,
        )

    private fun violations(input: ReadingInput): List<FieldViolation> =
        try {
            ReadingRules.validate(meterId, input, now)
            emptyList()
        } catch (e: InvalidRequestException) {
            e.violations
        }

    private fun codes(input: ReadingInput) = violations(input).map { it.field to it.code }

    @Test
    fun `a valid reading is accepted and its interval end is derived`() {
        val submission = ReadingRules.validate(meterId, validInput, now)

        assertThat(submission.intervalStart).isEqualTo(Instant.parse("2026-12-01T10:00:00Z"))
        assertThat(submission.intervalEnd).isEqualTo(Instant.parse("2026-12-01T10:15:00Z"))
        assertThat(submission.energyWh).isEqualTo(250)
    }

    @Test
    fun `timestamps with another offset are normalised to the same UTC instant`() {
        val withOffset = validInput.copy(intervalStart = "2026-12-01T11:00:00+01:00", intervalEnd = "2026-12-01T11:15:00+01:00")

        assertThat(ReadingRules.validate(meterId, withOffset, now)).isEqualTo(ReadingRules.validate(meterId, validInput, now))
    }

    @Test
    fun `an uppercase UUID is accepted and equals its lowercase form`() {
        val upper = validInput.copy(readingId = validInput.readingId!!.uppercase())

        assertThat(ReadingRules.validate(meterId, upper, now).readingId).isEqualTo(UUID.fromString(validInput.readingId))
    }

    @Test
    fun `missing fields are all reported together`() {
        val codes = codes(ReadingInput(null, null, null, null))

        assertThat(codes).containsExactlyInAnyOrder(
            "readingId" to "REQUIRED",
            "intervalStart" to "REQUIRED",
            "intervalEnd" to "REQUIRED",
            "energyWh" to "REQUIRED",
        )
    }

    @Test
    fun `reading ids must be canonical UUIDs`() {
        listOf("not-a-uuid", "1-1-1-1-1", "", "0b1c9d2e5f4a4d3b8a7c6e5f4d3c2b1a").forEach {
            assertThat(codes(validInput.copy(readingId = it))).containsExactly("readingId" to "INVALID_UUID")
        }
    }

    @Test
    fun `timestamps without an explicit offset or in another format are rejected`() {
        listOf("2026-12-01T10:00:00", "2026-12-01", "yesterday", "1764583200").forEach {
            assertThat(codes(validInput.copy(intervalStart = it))).contains("intervalStart" to "INVALID_TIMESTAMP")
        }
    }

    @Test
    fun `an interval that does not start on a UTC quarter-hour is rejected`() {
        val misaligned = validInput.copy(intervalStart = "2026-12-01T10:07:00Z", intervalEnd = "2026-12-01T10:22:00Z")
        val subSecond = validInput.copy(intervalStart = "2026-12-01T10:00:00.5Z", intervalEnd = "2026-12-01T10:15:00.5Z")

        assertThat(codes(misaligned)).containsExactly("intervalStart" to "NOT_QUARTER_HOUR_ALIGNED")
        assertThat(codes(subSecond)).containsExactly("intervalStart" to "NOT_QUARTER_HOUR_ALIGNED")
    }

    @Test
    fun `quarter-hour alignment is judged in UTC even when the offset is not a multiple of fifteen minutes`() {
        // 10:07+00:07 is 10:00Z (aligned in UTC, though its local minute is 07); 10:07Z written as 10:14+00:07 is not.
        val aligned = validInput.copy(intervalStart = "2026-12-01T10:07:00+00:07", intervalEnd = "2026-12-01T10:22:00+00:07")
        val misaligned = validInput.copy(intervalStart = "2026-12-01T10:15:00+00:07", intervalEnd = "2026-12-01T10:30:00+00:07")

        assertThat(ReadingRules.validate(meterId, aligned, now).intervalStart).isEqualTo(Instant.parse("2026-12-01T10:00:00Z"))
        assertThat(codes(misaligned)).containsExactly("intervalStart" to "NOT_QUARTER_HOUR_ALIGNED")
    }

    @Test
    fun `an interval end that is not exactly fifteen minutes after the start is rejected`() {
        listOf("2026-12-01T10:30:00Z", "2026-12-01T10:00:00Z", "2026-12-01T10:14:59Z").forEach {
            assertThat(codes(validInput.copy(intervalEnd = it))).containsExactly("intervalEnd" to "INVALID_INTERVAL_LENGTH")
        }
    }

    @Test
    fun `energy must be an integer within the allowed range`() {
        assertThat(ReadingRules.validate(meterId, validInput.copy(energyWh = 0), now).energyWh).isZero()
        assertThat(ReadingRules.validate(meterId, validInput.copy(energyWh = ReadingRules.MAX_ENERGY_WH), now).energyWh)
            .isEqualTo(ReadingRules.MAX_ENERGY_WH)
        listOf(-1L, ReadingRules.MAX_ENERGY_WH + 1, Long.MAX_VALUE, Long.MIN_VALUE).forEach {
            assertThat(codes(validInput.copy(energyWh = it))).containsExactly("energyWh" to "OUT_OF_RANGE")
        }
    }

    @Test
    fun `intervals before the supported floor are rejected`() {
        val old = validInput.copy(intervalStart = "1999-12-31T23:45:00Z", intervalEnd = "2000-01-01T00:00:00Z")

        assertThat(codes(old)).containsExactly("intervalStart" to "TOO_EARLY")
    }

    @Test
    fun `an interval is accepted once it has ended within the clock skew tolerance and not before`() {
        // The interval ends exactly now + tolerance: accepted. One quarter-hour later: rejected.
        val end = now.plus(ReadingRules.CLOCK_SKEW_TOLERANCE)
        val tolerated = Instant.parse("2026-12-10T12:00:00Z").plus(Duration.ofMinutes(5))
        assertThat(end).isEqualTo(tolerated)

        val justEnded = validInput.copy(intervalStart = "2026-12-10T11:45:00Z", intervalEnd = "2026-12-10T12:00:00Z")
        val notEnded = validInput.copy(intervalStart = "2026-12-10T12:00:00Z", intervalEnd = "2026-12-10T12:15:00Z")
        val future = validInput.copy(intervalStart = "2030-01-01T00:00:00Z", intervalEnd = "2030-01-01T00:15:00Z")

        assertThat(ReadingRules.validate(meterId, justEnded, now).intervalEnd).isEqualTo(Instant.parse("2026-12-10T12:00:00Z"))
        assertThat(codes(notEnded)).containsExactly("intervalStart" to "INTERVAL_NOT_ENDED")
        assertThat(codes(future)).containsExactly("intervalStart" to "INTERVAL_NOT_ENDED")
    }

    @Test
    fun `query defaults are applied`() {
        val query = ReadingRules.query(null, null, null, null)

        assertThat(query).isEqualTo(ReadingQuery(0, ReadingRules.DEFAULT_PAGE_SIZE, null, null))
    }

    @Test
    fun `page size and page number are bounded`() {
        listOf(0, -1, ReadingRules.MAX_PAGE_SIZE + 1).forEach {
            assertThatThrownBy { ReadingRules.query(0, it, null, null) }
                .isInstanceOfSatisfying(InvalidRequestException::class.java) { e ->
                    assertThat(
                        e.violations.map { v ->
                            v.field
                        },
                    ).containsExactly("size")
                }
        }
        assertThatThrownBy { ReadingRules.query(-1, 10, null, null) }
            .isInstanceOfSatisfying(InvalidRequestException::class.java) { e ->
                assertThat(
                    e.violations.map { v ->
                        v.field
                    },
                ).containsExactly("page")
            }
        assertThat(ReadingRules.query(0, ReadingRules.MAX_PAGE_SIZE, null, null).size).isEqualTo(ReadingRules.MAX_PAGE_SIZE)
    }

    @Test
    fun `a range must be ordered and no longer than the maximum span`() {
        assertThatThrownBy { ReadingRules.query(0, 10, "2026-12-02T00:00:00Z", "2026-12-01T00:00:00Z") }
            .isInstanceOfSatisfying(
                InvalidRequestException::class.java,
            ) { e -> assertThat(e.violations.single().code).isEqualTo("INVALID_RANGE") }
        assertThatThrownBy { ReadingRules.query(0, 10, "2026-01-01T00:00:00Z", "2026-02-02T00:00:00Z") }
            .isInstanceOfSatisfying(
                InvalidRequestException::class.java,
            ) { e -> assertThat(e.violations.single().code).isEqualTo("RANGE_TOO_LARGE") }

        val exactlyMax = ReadingRules.query(0, 10, "2026-01-01T00:00:00Z", "2026-02-01T00:00:00Z")
        assertThat(exactlyMax.from).isEqualTo(Instant.parse("2026-01-01T00:00:00Z"))
    }

    @Test
    fun `range bounds outside the supported window are rejected`() {
        listOf("+999999999-01-01T00:00:00Z", "1999-12-31T23:59:59Z", "-999999999-01-01T00:00:00Z").forEach {
            assertThatThrownBy { ReadingRules.query(0, 10, it, null) }
                .isInstanceOfSatisfying(InvalidRequestException::class.java) { e ->
                    assertThat(e.violations.map { v -> v.field to v.code }).containsExactly("from" to "OUT_OF_RANGE")
                }
        }
    }

    @Test
    fun `malformed range timestamps are reported by field`() {
        assertThatThrownBy { ReadingRules.query(0, 10, "tomorrow", null) }
            .isInstanceOfSatisfying(InvalidRequestException::class.java) {
                assertThat(it.violations.map { v -> v.field to v.code }).containsExactly("from" to "INVALID_TIMESTAMP")
            }
    }

    @Test
    fun `range bounds are rounded up to the next microsecond so comparisons stay exact`() {
        val query = ReadingRules.query(0, 10, "2026-12-01T10:00:00.000000001Z", "2026-12-01T10:15:00.0000004Z")
        assertThat(query.from).isEqualTo(Instant.parse("2026-12-01T10:00:00.000001Z"))
        assertThat(query.to).isEqualTo(Instant.parse("2026-12-01T10:15:00.000001Z"))
    }

    @Test
    fun `bounds already on a microsecond are unchanged`() {
        val query = ReadingRules.query(0, 10, "2026-12-01T10:00:00.000001Z", "2026-12-01T10:15:00Z")
        assertThat(query.from).isEqualTo(Instant.parse("2026-12-01T10:00:00.000001Z"))
        assertThat(query.to).isEqualTo(Instant.parse("2026-12-01T10:15:00Z"))
    }

    @Test
    fun `the largest accepted bound does not overflow when rounded`() {
        val query = ReadingRules.query(0, 10, "9999-12-31T00:00:00Z", null)
        assertThat(query.from).isEqualTo(Instant.parse("9999-12-31T00:00:00Z"))
    }

    @Test
    fun `a bound just past the supported window is rejected before any rounding`() {
        assertThatThrownBy { ReadingRules.query(0, 10, "9999-12-31T00:00:00.000000001Z", null) }
            .isInstanceOfSatisfying(InvalidRequestException::class.java) {
                assertThat(it.violations.map { v -> v.field to v.code }).containsExactly("from" to "OUT_OF_RANGE")
            }
    }
}
