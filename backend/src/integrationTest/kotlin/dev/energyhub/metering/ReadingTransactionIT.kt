package dev.energyhub.metering

import dev.energyhub.PostgresTestSupport
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.context.annotation.Import
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.test.context.DynamicPropertyRegistry
import org.springframework.test.context.DynamicPropertySource
import org.springframework.transaction.IllegalTransactionStateException
import org.springframework.transaction.PlatformTransactionManager
import org.springframework.transaction.TransactionDefinition
import org.springframework.transaction.support.TransactionTemplate
import java.util.UUID

/** The idempotent insert relies on READ COMMITTED; joining a stricter transaction must fail, not degrade silently. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.NONE)
@Import(FixedClockConfiguration::class)
class ReadingTransactionIT {
    @Autowired
    private lateinit var metering: MeteringService

    @Autowired
    private lateinit var transactions: PlatformTransactionManager

    @Autowired
    private lateinit var jdbc: JdbcTemplate

    private fun input(n: Int) =
        Payloads.start(n).let { ReadingInput(UUID.randomUUID().toString(), it.toString(), it.plusSeconds(900).toString(), 5) }

    @Test
    fun `submitting inside a stricter outer transaction is refused and writes nothing`() {
        val meter = jdbc.insertMeter()
        val outer = TransactionTemplate(transactions).apply { isolationLevel = TransactionDefinition.ISOLATION_REPEATABLE_READ }

        assertThatThrownBy { outer.execute { metering.submit(meter, input(40)) } }
            .isInstanceOf(IllegalTransactionStateException::class.java)

        assertThat(jdbc.readingCount(meter)).isZero()
    }

    @Test
    fun `submitting inside a compatible outer transaction joins it`() {
        val meter = jdbc.insertMeter()
        val outer = TransactionTemplate(transactions).apply { isolationLevel = TransactionDefinition.ISOLATION_READ_COMMITTED }

        val result = outer.execute { metering.submit(meter, input(40)) }

        assertThat(result).isInstanceOf(SubmissionResult.Created::class.java)
        assertThat(jdbc.readingCount(meter)).isEqualTo(1)
    }

    companion object {
        @JvmStatic
        @DynamicPropertySource
        fun database(registry: DynamicPropertyRegistry) = PostgresTestSupport.registerConnection(registry)
    }
}
