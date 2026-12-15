package ru.severnoyesiyanieBack.application.port

import ru.severnoyesiyanieBack.application.OrderCreatedEvent

fun interface OrderCreatedEvents {
    fun enqueue(event: OrderCreatedEvent)
}
