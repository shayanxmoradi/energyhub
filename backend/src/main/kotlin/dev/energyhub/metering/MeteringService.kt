package dev.energyhub.metering

import dev.energyhub.metering.internal.persistence.MeterRepository
import dev.energyhub.metering.internal.persistence.ReadingEntity
import dev.energyhub.metering.internal.persistence.ReadingRepository
import org.springframework.data.domain.PageRequest
import org.springframework.data.domain.Sort
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Isolation
import org.springframework.transaction.annotation.Transactional
import java.time.Clock
import java.time.Instant
import java.time.temporal.ChronoUnit
import java.util.UUID

/**
 * Public use cases of the metering module. Meters are never created here: an unknown meter is
 * [MeterNotFoundException], and it takes precedence over payload validation errors because the
 * meter identifies the resource being addressed.
 *
 * Idempotency and concurrency rest on the two unique constraints in V2, not on the pre-checks.
 */
@Service
class MeteringService(
    private val meters: MeterRepository,
    private val readings: ReadingRepository,
    private val clock: Clock,
) {
    // READ COMMITTED is required, not inherited: after the insert waits for a concurrent winner, the
    // next statement must see that winner's committed row. Under a stricter level it would not.
    @Transactional(isolation = Isolation.READ_COMMITTED)
    fun submit(
        meterId: UUID,
        input: ReadingInput,
    ): SubmissionResult {
        requireMeter(meterId)
        // PostgreSQL stores microseconds; truncate so the 201 body equals what GET and replays return.
        val now = clock.instant().truncatedTo(ChronoUnit.MICROS)
        val submission = ReadingRules.validate(meterId, input, now)

        val inserted =
            readings.insertIfAbsent(
                meterId = submission.meterId,
                readingId = submission.readingId,
                intervalStart = submission.intervalStart,
                intervalEnd = submission.intervalEnd,
                energyWh = submission.energyWh,
                submittedAt = now,
            )
        if (inserted == 1) {
            return SubmissionResult.Created(
                Reading(meterId, submission.readingId, submission.intervalStart, submission.intervalEnd, submission.energyWh, now),
            )
        }
        return classifyExisting(submission)
    }

    @Transactional(readOnly = true)
    fun get(
        meterId: UUID,
        readingId: UUID,
    ): Reading {
        requireMeter(meterId)
        return readings.findByMeterIdAndReadingId(meterId, readingId)?.toReading()
            ?: throw ReadingNotFoundException(meterId, readingId)
    }

    @Transactional(readOnly = true)
    fun list(
        meterId: UUID,
        page: Int?,
        size: Int?,
        from: String?,
        to: String?,
    ): ReadingPage {
        requireMeter(meterId)
        val query = ReadingRules.query(page, size, from, to)
        val pageable = PageRequest.of(query.page, query.size, Sort.by(Sort.Direction.ASC, "intervalStart"))
        val page =
            readings.findByMeterIdAndIntervalStartGreaterThanEqualAndIntervalStartLessThan(
                meterId,
                query.from ?: ReadingRules.EARLIEST_INTERVAL_START,
                query.to ?: FAR_FUTURE,
                pageable,
            )
        return ReadingPage(page.content.map { it.toReading() }, query.page, query.size, page.totalElements, page.totalPages)
    }

    private fun requireMeter(meterId: UUID) {
        if (!meters.existsByMeterId(meterId)) throw MeterNotFoundException(meterId)
    }

    /**
     * Called when the insert found a committed row on either unique constraint. [submit] declares
     * READ COMMITTED so that this lookup takes a fresh snapshot that sees the winner's row.
     */
    private fun classifyExisting(submission: ReadingSubmission): SubmissionResult {
        val sameId = readings.findByMeterIdAndReadingId(submission.meterId, submission.readingId)
        if (sameId != null) {
            val existing = sameId.toReading()
            if (existing.intervalStart == submission.intervalStart && existing.energyWh == submission.energyWh) {
                return SubmissionResult.Replayed(existing)
            }
            throw ReadingConflictException(ConflictReason.READING_ID_REUSED, "The reading id was already used with different data")
        }
        check(readings.findByMeterIdAndIntervalStart(submission.meterId, submission.intervalStart) != null) {
            "Insert reported a conflict but no conflicting row is visible"
        }
        throw ReadingConflictException(ConflictReason.INTERVAL_ALREADY_REPORTED, "A different reading already exists for this interval")
    }

    private fun ReadingEntity.toReading() = Reading(meterId, readingId, intervalStart, intervalEnd, energyWh, submittedAt)

    private companion object {
        val FAR_FUTURE: Instant = Instant.parse("9999-12-31T00:00:00Z")
    }
}
