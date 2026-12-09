package archfixtures.cycle.alpha

import archfixtures.cycle.beta.BetaService

class AlphaService(
    private val beta: BetaService,
) {
    fun name(): String = "alpha-" + beta.hashCode()
}
