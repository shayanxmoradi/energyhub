package archfixtures.valid.shipping

import archfixtures.valid.orders.OrderService

class ShippingService(
    private val orders: OrderService,
) {
    fun ship(): String = orders.placeOrder()
}
