package dev.energyhub.metering.internal.persistence

import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.Id
import jakarta.persistence.Table
import org.hibernate.annotations.Immutable
import java.util.UUID

/** Read-only view of a synthetic meter. Meters are created by fixtures or migrations, never by the API. */
@Entity
@Immutable
@Table(name = "meter", schema = "metering")
class MeterEntity(
    @Id
    @Column(name = "meter_id")
    var meterId: UUID,
    @Column(name = "customer_reference", nullable = false)
    var customerReference: String,
)
