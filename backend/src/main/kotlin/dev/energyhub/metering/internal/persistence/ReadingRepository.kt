package dev.energyhub.metering.internal.persistence

import org.springframework.data.domain.Page
import org.springframework.data.domain.Pageable
import org.springframework.data.jpa.repository.Modifying
import org.springframework.data.jpa.repository.Query
import org.springframework.data.repository.Repository
import org.springframework.data.repository.query.Param
import java.time.Instant
import java.util.UUID

interface ReadingRepository : Repository<ReadingEntity, Long> {
    fun findByMeterIdAndReadingId(
        meterId: UUID,
        readingId: UUID,
    ): ReadingEntity?

    fun findByMeterIdAndIntervalStart(
        meterId: UUID,
        intervalStart: Instant,
    ): ReadingEntity?

    /** The caller supplies the sort; it must be unique per meter (interval_start) for stable paging. */
    fun findByMeterIdAndIntervalStartGreaterThanEqualAndIntervalStartLessThan(
        meterId: UUID,
        from: Instant,
        to: Instant,
        pageable: Pageable,
    ): Page<ReadingEntity>

    /**
     * Inserts unless either unique constraint (meter + reading id, meter + interval start) already
     * holds a row, returning the number of rows inserted (0 or 1). A conflicting concurrent insert
     * makes this statement wait for the other transaction to finish, so a result of 0 means a
     * committed row exists. Unlike `save`, a duplicate does not abort the surrounding transaction,
     * so the caller can read the winner and decide between replay and conflict.
     */
    @Modifying
    @Query(
        value = """
            INSERT INTO metering.reading
                (meter_id, reading_id, interval_start, interval_end, energy_wh, submitted_at)
            VALUES (:meterId, :readingId, :intervalStart, :intervalEnd, :energyWh, :submittedAt)
            ON CONFLICT DO NOTHING
        """,
        nativeQuery = true,
    )
    fun insertIfAbsent(
        @Param("meterId") meterId: UUID,
        @Param("readingId") readingId: UUID,
        @Param("intervalStart") intervalStart: Instant,
        @Param("intervalEnd") intervalEnd: Instant,
        @Param("energyWh") energyWh: Long,
        @Param("submittedAt") submittedAt: Instant,
    ): Int
}
