package dev.energyhub.metering.internal.web

import dev.energyhub.metering.Reading
import dev.energyhub.metering.ReadingInput
import dev.energyhub.metering.ReadingPage
import io.swagger.v3.oas.annotations.media.Schema
import java.time.Instant
import java.util.UUID

@Schema(description = "A 15-minute interval consumption reading submitted by a meter simulator.")
data class SubmitReadingRequest(
    @field:Schema(
        requiredMode = Schema.RequiredMode.REQUIRED,
        format = "uuid",
        description = "Client-generated stable id (canonical UUID). Reusing it with identical data is a safe replay.",
        example = "0b1c9d2e-5f4a-4d3b-8a7c-6e5f4d3c2b1a",
    )
    val readingId: String?,
    @field:Schema(
        requiredMode = Schema.RequiredMode.REQUIRED,
        format = "date-time",
        description = "Interval start, ISO-8601 with explicit offset, aligned to a UTC quarter-hour.",
        example = "2026-12-01T10:00:00Z",
    )
    val intervalStart: String?,
    @field:Schema(
        requiredMode = Schema.RequiredMode.REQUIRED,
        format = "date-time",
        description = "Interval end; must be exactly 15 minutes after intervalStart.",
        example = "2026-12-01T10:15:00Z",
    )
    val intervalEnd: String?,
    @field:Schema(
        requiredMode = Schema.RequiredMode.REQUIRED,
        minimum = "0",
        maximum = "100000000",
        description = "Consumed energy in integer watt-hours.",
        example = "250",
    )
    val energyWh: Long?,
) {
    fun toInput() = ReadingInput(readingId, intervalStart, intervalEnd, energyWh)
}

@Schema(description = "A stored reading. Timestamps are UTC and rendered with a Z offset.")
data class ReadingResponse(
    val meterId: UUID,
    val readingId: UUID,
    val intervalStart: Instant,
    val intervalEnd: Instant,
    val energyWh: Long,
    val submittedAt: Instant,
) {
    companion object {
        fun from(reading: Reading) =
            ReadingResponse(
                reading.meterId,
                reading.readingId,
                reading.intervalStart,
                reading.intervalEnd,
                reading.energyWh,
                reading.submittedAt,
            )
    }
}

@Schema(description = "One page of readings ordered by intervalStart ascending.")
data class ReadingPageResponse(
    val items: List<ReadingResponse>,
    val page: Int,
    val size: Int,
    val totalItems: Long,
    val totalPages: Int,
) {
    companion object {
        fun from(page: ReadingPage) =
            ReadingPageResponse(page.items.map(ReadingResponse::from), page.page, page.size, page.totalItems, page.totalPages)
    }
}
