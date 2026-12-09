package archfixtures.cycle.beta

import archfixtures.cycle.alpha.AlphaService

class BetaService(
    private val alpha: AlphaService,
) {
    fun name(): String = "beta-" + alpha.hashCode()
}
