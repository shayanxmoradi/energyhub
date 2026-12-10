package dev.energyhub.config

import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.config.YamlPropertiesFactoryBean
import org.springframework.core.io.ClassPathResource

/** Docker-free guard: the shipped defaults must keep every database wait bounded (see ENGINEERING_STANDARDS). */
class DatabaseTimeoutConfigurationTest {
    private val properties =
        YamlPropertiesFactoryBean()
            .apply { setResources(ClassPathResource("application.yaml")) }
            .`object`!!

    @Test
    fun `every pooled session gets a lock timeout and a statement timeout with documented defaults`() {
        val options = properties.getProperty("spring.datasource.hikari.data-source-properties.options")

        assertThat(options).contains("-c lock_timeout=\${ENERGYHUB_DB_LOCK_TIMEOUT_MS:2000}")
        assertThat(options).contains("-c statement_timeout=\${ENERGYHUB_DB_STATEMENT_TIMEOUT_MS:5000}")
    }

    @Test
    fun `waiting for a pooled connection is bounded`() {
        assertThat(properties.getProperty("spring.datasource.hikari.connection-timeout")).isEqualTo("5000")
    }
}
