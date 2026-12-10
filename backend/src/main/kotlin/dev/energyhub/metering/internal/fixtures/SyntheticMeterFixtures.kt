package dev.energyhub.metering.internal.fixtures

import org.slf4j.LoggerFactory
import org.springframework.boot.ApplicationArguments
import org.springframework.boot.ApplicationRunner
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty
import org.springframework.jdbc.core.simple.JdbcClient
import org.springframework.stereotype.Component
import java.util.UUID

/** Deterministic synthetic meters for a reproducible local demonstration. Stable ids, no real data. */
object SyntheticMeters {
    val RESIDENTIAL_A: UUID = UUID.fromString("00000000-0000-4000-8000-000000000001")
    val RESIDENTIAL_B: UUID = UUID.fromString("00000000-0000-4000-8000-000000000002")
    val SMALL_BUSINESS: UUID = UUID.fromString("00000000-0000-4000-8000-000000000003")

    val ALL: Map<UUID, String> =
        linkedMapOf(
            RESIDENTIAL_A to "DEMO-CUSTOMER-001",
            RESIDENTIAL_B to "DEMO-CUSTOMER-001",
            SMALL_BUSINESS to "DEMO-CUSTOMER-002",
        )
}

/**
 * Opt-in: absent unless `energyhub.metering.fixtures.enabled=true` (environment variable
 * `ENERGYHUB_METERING_FIXTURES_ENABLED`). It is not a Flyway migration on purpose: turning a
 * migration location on and off later would fail Flyway validation. Idempotent, so restarts are safe.
 */
@Component
@ConditionalOnProperty(name = ["energyhub.metering.fixtures.enabled"], havingValue = "true")
class SyntheticMeterFixtures(
    private val jdbc: JdbcClient,
) : ApplicationRunner {
    private val log = LoggerFactory.getLogger(SyntheticMeterFixtures::class.java)

    override fun run(args: ApplicationArguments) {
        var created = 0
        SyntheticMeters.ALL.forEach { (meterId, customerReference) ->
            created +=
                jdbc
                    .sql("INSERT INTO metering.meter (meter_id, customer_reference) VALUES (:id, :customer) ON CONFLICT DO NOTHING")
                    .param("id", meterId)
                    .param("customer", customerReference)
                    .update()
        }
        log.warn(
            "Synthetic demo meter fixtures are ENABLED ({} of {} created). Never enable them in production.",
            created,
            SyntheticMeters.ALL.size,
        )
    }
}
