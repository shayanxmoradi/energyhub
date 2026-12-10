package dev.energyhub.metering

import java.time.DateTimeException
import java.time.Duration
import java.time.Instant
import java.time.OffsetDateTime
import java.time.temporal.ChronoUnit
import java.util.UUID

/**
 * Domain rules for interval readings (docs/product/PRODUCT_SPEC.md). They are enforced here for clear
 * errors and again by database constraints (V2 migration) because only the database can make
 * concurrent writes safe.
 */
object ReadingRules {
    val INTERVAL: Duration = Duration.ofMinutes(15)
    const val MAX_ENERGY_WH = 100_000_000L
    val EARLIEST_INTERVAL_START: Instant = Instant.parse("2000-01-01T00:00:00Z")

    /** An interval may be reported once it has ended, allowing for modest clock skew of the sender. */
    val CLOCK_SKEW_TOLERANCE: Duration = Duration.ofMinutes(5)

    const val DEFAULT_PAGE_SIZE = 50
    const val MAX_PAGE_SIZE = 100
    const val MAX_PAGE = 100_000
    val MAX_QUERY_SPAN: Duration = Duration.ofDays(31)

    /** Upper bound for range filters; far below the limit PostgreSQL timestamptz supports. */
    val LATEST_QUERY_BOUND: Instant = Instant.parse("9999-12-31T00:00:00Z")

    fun validate(
        meterId: UUID,
        input: ReadingInput,
        now: Instant,
    ): ReadingSubmission {
        val violations = mutableListOf<FieldViolation>()

        val readingId = input.readingId.parseUuid("readingId", violations)
        val start = input.intervalStart.parseInstant("intervalStart", violations)
        val end = input.intervalEnd.parseInstant("intervalEnd", violations)
        val energy = input.energyWh
        if (energy == null) {
            violations += FieldViolation("energyWh", "REQUIRED", "energyWh is required")
        } else if (energy !in 0..MAX_ENERGY_WH) {
            violations += FieldViolation("energyWh", "OUT_OF_RANGE", "energyWh must be between 0 and $MAX_ENERGY_WH")
        }

        if (start != null) {
            if (start.epochSecond % INTERVAL.seconds != 0L || start.nano != 0) {
                violations +=
                    FieldViolation("intervalStart", "NOT_QUARTER_HOUR_ALIGNED", "intervalStart must be aligned to a UTC quarter-hour")
            } else if (start < EARLIEST_INTERVAL_START) {
                violations += FieldViolation("intervalStart", "TOO_EARLY", "intervalStart must not be before $EARLIEST_INTERVAL_START")
            } else if (start.plus(INTERVAL) > now.plus(CLOCK_SKEW_TOLERANCE)) {
                violations += FieldViolation("intervalStart", "INTERVAL_NOT_ENDED", "the interval must have ended before it is reported")
            }
            if (end != null && end != start.plus(INTERVAL)) {
                violations +=
                    FieldViolation("intervalEnd", "INVALID_INTERVAL_LENGTH", "intervalEnd must be exactly 15 minutes after intervalStart")
            }
        }

        if (violations.isNotEmpty() || readingId == null || start == null || energy == null) {
            throw InvalidRequestException(violations)
        }
        return ReadingSubmission(meterId, readingId, start, energy)
    }

    /** Path ids are held to the same canonical form as body ids; `UUID.fromString` alone accepts `1-1-1-1-1`. */
    fun pathId(
        field: String,
        value: String,
    ): UUID {
        val violations = mutableListOf<FieldViolation>()
        val id = value.parseUuid(field, violations)
        if (id == null) throw InvalidRequestException(violations)
        return id
    }

    fun query(
        page: Int?,
        size: Int?,
        from: String?,
        to: String?,
    ): ReadingQuery {
        val violations = mutableListOf<FieldViolation>()
        val pageNumber = page ?: 0
        val pageSize = size ?: DEFAULT_PAGE_SIZE
        if (pageNumber !in 0..MAX_PAGE) {
            violations += FieldViolation("page", "OUT_OF_RANGE", "page must be between 0 and $MAX_PAGE")
        }
        if (pageSize !in 1..MAX_PAGE_SIZE) {
            violations += FieldViolation("size", "OUT_OF_RANGE", "size must be between 1 and $MAX_PAGE_SIZE")
        }
        val fromInstant = from?.parseInstant("from", violations)
        val toInstant = to?.parseInstant("to", violations)

        fun checkWindow(
            field: String,
            value: Instant?,
        ) {
            if (value != null && (value < EARLIEST_INTERVAL_START || value > LATEST_QUERY_BOUND)) {
                violations +=
                    FieldViolation(field, "OUT_OF_RANGE", "$field must be between $EARLIEST_INTERVAL_START and $LATEST_QUERY_BOUND")
            }
        }
        checkWindow("from", fromInstant)
        checkWindow("to", toInstant)
        if (violations.isEmpty() && fromInstant != null && toInstant != null) {
            if (!fromInstant.isBefore(toInstant)) {
                violations += FieldViolation("to", "INVALID_RANGE", "to must be after from")
            } else if (Duration.between(fromInstant, toInstant) > MAX_QUERY_SPAN) {
                violations += FieldViolation("to", "RANGE_TOO_LARGE", "the range must not exceed ${MAX_QUERY_SPAN.toDays()} days")
            }
        }
        if (violations.isNotEmpty()) throw InvalidRequestException(violations)
        return ReadingQuery(pageNumber, pageSize, fromInstant?.ceilToMicros(), toInstant?.ceilToMicros())
    }

    /**
     * Stored instants have microsecond precision, accepted bounds nanosecond precision. For a stored
     * value s, both `s >= b` and `s < b` are decided exactly by the smallest microsecond not before b:
     * `s >= b` iff `s >= ceil(b)`, and `s < b` iff `s < ceil(b)`. Truncating or rounding to nearest
     * would flip these results for bounds that fall between two microseconds. Bounds are validated to
     * be at most [LATEST_QUERY_BOUND], so the ceiling cannot overflow.
     */
    private fun Instant.ceilToMicros(): Instant {
        val floor = truncatedTo(ChronoUnit.MICROS)
        return if (floor == this) this else floor.plus(1, ChronoUnit.MICROS)
    }

    private fun String?.parseUuid(
        field: String,
        violations: MutableList<FieldViolation>,
    ): UUID? {
        if (this == null) {
            violations += FieldViolation(field, "REQUIRED", "$field is required")
            return null
        }
        return try {
            UUID.fromString(this).takeIf { it.toString() == lowercase() }
                ?: throw IllegalArgumentException()
        } catch (_: IllegalArgumentException) {
            violations += FieldViolation(field, "INVALID_UUID", "$field must be a canonical UUID")
            null
        }
    }

    /** Requires an explicit offset (`Z` or `+01:00`) and normalises to UTC. */
    private fun String?.parseInstant(
        field: String,
        violations: MutableList<FieldViolation>,
    ): Instant? {
        if (this == null) {
            violations += FieldViolation(field, "REQUIRED", "$field is required")
            return null
        }
        return try {
            OffsetDateTime.parse(this).toInstant()
        } catch (_: DateTimeException) {
            violations += FieldViolation(field, "INVALID_TIMESTAMP", "$field must be an ISO-8601 timestamp with an explicit offset")
            null
        }
    }
}
