package archfixtures.internalaccess.orders

import archfixtures.internalaccess.orders.internal.PriceCalculator

class OrderService(
    private val calculator: PriceCalculator,
) {
    fun total(): Int = calculator.price()
}
