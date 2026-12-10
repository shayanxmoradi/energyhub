package dev.energyhub.metering.internal.persistence

import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.GeneratedValue
import jakarta.persistence.GenerationType
import jakarta.persistence.Id
import jakarta.persistence.Table
import org.hibernate.annotations.Immutable
import java.time.Instant
import java.util.UUID

/**
 * A stored interval reading. Rows are written only through [ReadingRepository.insertIfAbsent]
 * (a single atomic statement), never by flushing this entity, and are never updated.
 */
@Entity
@Immutable
@Table(name = "reading", schema = "metering")
class ReadingEntity(
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    var id: Long?,
    @Column(name = "meter_id", nullable = false)
    var meterId: UUID,
    @Column(name = "reading_id", nullable = false)
    var readingId: UUID,
    @Column(name = "interval_start", nullable = false)
    var intervalStart: Instant,
    @Column(name = "interval_end", nullable = false)
    var intervalEnd: Instant,
    @Column(name = "energy_wh", nullable = false)
    var energyWh: Long,
    @Column(name = "submitted_at", nullable = false)
    var submittedAt: Instant,
)
