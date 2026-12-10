package dev.energyhub.metering.internal.persistence

import org.springframework.data.repository.Repository
import java.util.UUID

interface MeterRepository : Repository<MeterEntity, UUID> {
    fun existsByMeterId(meterId: UUID): Boolean
}
