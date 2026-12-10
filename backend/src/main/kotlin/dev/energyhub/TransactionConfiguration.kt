package dev.energyhub

import org.springframework.boot.transaction.autoconfigure.TransactionManagerCustomizer
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.orm.jpa.JpaTransactionManager

@Configuration(proxyBeanMethods = false)
class TransactionConfiguration {
    /**
     * By default a `@Transactional` method that joins an outer transaction silently ignores its own
     * isolation level. With validation on, joining a transaction whose isolation differs from the
     * declared one fails fast, so a use case that depends on an isolation level never runs under another.
     */
    @Bean
    fun strictJoinedTransactions(): TransactionManagerCustomizer<JpaTransactionManager> =
        TransactionManagerCustomizer { it.isValidateExistingTransaction = true }
}
