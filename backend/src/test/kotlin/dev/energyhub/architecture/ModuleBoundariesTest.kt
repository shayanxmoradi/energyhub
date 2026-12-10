package dev.energyhub.architecture

import dev.energyhub.EnergyHubApplication
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatCode
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.junit.jupiter.api.Test
import org.springframework.modulith.core.ApplicationModules

class ModuleBoundariesTest {
    @Test
    fun `application modules respect their boundaries`() {
        assertThatCode { ApplicationModules.of(EnergyHubApplication::class.java).verify() }
            .doesNotThrowAnyException()
    }

    @Test
    fun `the metering module is discovered in the real application`() {
        val modules = ApplicationModules.of(EnergyHubApplication::class.java)

        assertThat(modules.map { it.identifier.toString() }).containsExactly("metering")
    }

    @Test
    fun `a module using another module's public API is accepted`() {
        val modules = ApplicationModules.of("archfixtures.valid")

        assertThat(modules.map { it.identifier.toString() }).containsExactlyInAnyOrder("orders", "shipping")
        assertThatCode { modules.verify() }.doesNotThrowAnyException()
    }

    @Test
    fun `a module reaching into another module's internal package is rejected`() {
        assertThatThrownBy { ApplicationModules.of("archfixtures.internalaccess").verify() }
            .hasMessageContaining("Module 'shipping' depends on non-exposed type")
            .hasMessageContaining("archfixtures.internalaccess.orders.internal.PriceCalculator")
    }

    @Test
    fun `a dependency cycle between modules is rejected`() {
        assertThatThrownBy { ApplicationModules.of("archfixtures.cycle").verify() }
            .hasMessageContaining("Cycle detected")
            .hasMessageContaining("alpha")
            .hasMessageContaining("beta")
    }
}
