package dev.energyhub.metering

import java.util.UUID

data class FieldViolation(
    val field: String,
    val code: String,
    val message: String,
)

class InvalidRequestException(
    val violations: List<FieldViolation>,
) : RuntimeException("Request validation failed: ${violations.joinToString { it.field }}")

class MeterNotFoundException(
    val meterId: UUID,
) : RuntimeException("Meter not found: $meterId")

class ReadingNotFoundException(
    val meterId: UUID,
    val readingId: UUID,
) : RuntimeException("Reading not found: $readingId for meter $meterId")

enum class ConflictReason {
    /** The reading id exists for this meter with different data. */
    READING_ID_REUSED,

    /** A different reading already occupies this meter and interval. */
    INTERVAL_ALREADY_REPORTED,
}

class ReadingConflictException(
    val reason: ConflictReason,
    message: String,
) : RuntimeException(message)
