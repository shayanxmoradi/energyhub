package dev.energyhub.metering

import java.time.Instant
import java.util.UUID

/** Untrusted reading submission as received at the boundary; everything is validated by [ReadingRules]. */
data class ReadingInput(
    val readingId: String?,
    val intervalStart: String?,
    val intervalEnd: String?,
    val energyWh: Long?,
)

/** A reading that satisfies every domain rule. The interval is always exactly [ReadingRules.INTERVAL]. */
data class ReadingSubmission(
    val meterId: UUID,
    val readingId: UUID,
    val intervalStart: Instant,
    val energyWh: Long,
) {
    val intervalEnd: Instant get() = intervalStart.plus(ReadingRules.INTERVAL)
}

/** A stored reading. Instants are UTC; the API renders them with an explicit `Z` offset. */
data class Reading(
    val meterId: UUID,
    val readingId: UUID,
    val intervalStart: Instant,
    val intervalEnd: Instant,
    val energyWh: Long,
    val submittedAt: Instant,
)

sealed interface SubmissionResult {
    val reading: Reading

    /** The submission was stored by this call. */
    data class Created(
        override val reading: Reading,
    ) : SubmissionResult

    /** An identical submission already existed; nothing was written. */
    data class Replayed(
        override val reading: Reading,
    ) : SubmissionResult
}

/** Validated paging and range options. Ordering is fixed: interval start ascending, unique per meter. */
data class ReadingQuery(
    val page: Int,
    val size: Int,
    val from: Instant?,
    val to: Instant?,
)

data class ReadingPage(
    val items: List<Reading>,
    val page: Int,
    val size: Int,
    val totalItems: Long,
    val totalPages: Int,
)
