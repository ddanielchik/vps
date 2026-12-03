package ru.severnoyesiyanieBack.application

data class OrderCreatedEvent(val orderId: Int, val visitId: Int, val clientId: Int)

fun interface OrderCreatedEvents {
    fun enqueue(event: OrderCreatedEvent)
}
