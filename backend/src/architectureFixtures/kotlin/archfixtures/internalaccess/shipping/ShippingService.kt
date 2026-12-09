package archfixtures.internalaccess.shipping

import archfixtures.internalaccess.orders.internal.PriceCalculator

class ShippingService(
    private val calculator: PriceCalculator,
) {
    fun cost(): Int = calculator.price()
}
