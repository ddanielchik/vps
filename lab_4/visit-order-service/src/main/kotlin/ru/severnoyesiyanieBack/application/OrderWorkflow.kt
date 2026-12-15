package ru.severnoyesiyanieBack.application

import ru.severnoyesiyanieBack.application.port.OrderCreatedEvents
import ru.severnoyesiyanieBack.application.port.OrderStore
import ru.severnoyesiyanieBack.application.port.VisitOrderEvents
import java.math.BigDecimal
import ru.severnoyesiyanieBack.domain.VisitActor
import ru.severnoyesiyanieBack.domain.VisitRejected
import ru.severnoyesiyanieBack.domain.VisitRejection
import ru.severnoyesiyanieBack.domain.VisitRules
import ru.severnoyesiyanieBack.domain.VisitState
import ru.severnoyesiyanieBack.domain.UserRole
import ru.severnoyesiyanieBack.domain.exception.OrderNotFoundException
import ru.severnoyesiyanieBack.domain.exception.VisitNotFoundException

data class RequestedOrderLine(val menuItemId: Int, val quantity: Int)
data class ProductPrice(val name: String, val price: BigDecimal)
data class PricedOrderLine(val menuItemId: Int, val quantity: Int, val name: String, val unitPrice: BigDecimal)

interface OrderState {
    val idOrder: Int?
    val visit: VisitState
    var workerId: Int?
}

class OrderWorkflow<Visit : VisitState, Order : OrderState>(
    private val orders: OrderStore<Visit, Order>,
    private val findUser: (Int) -> VisitActor,
    private val findProduct: (Int) -> ProductPrice,
    private val createdEvents: OrderCreatedEvents,
    private val events: VisitOrderEvents
) {
    fun place(visitId: Int, items: List<RequestedOrderLine>, actorId: Int): Order {
        val actor = findUser(actorId)
        if (actor.role != UserRole.CLIENT && actor.role != UserRole.WAITER) {
            throw VisitRejected(VisitRejection.FORBIDDEN, "Only clients and waiters can place orders")
        }
        val visit = orders.findVisit(visitId) ?: throw VisitNotFoundException(visitId)
        VisitRules.requireVisitAccess(visit, VisitRules.ownVisitsOnly(actor))
        VisitRules.requireOpen(visit, visitId)

        val prices = items.map { it.menuItemId }.distinct().associateWith(findProduct)
        val lines = items.map { item ->
            val product = prices.getValue(item.menuItemId)
            PricedOrderLine(item.menuItemId, item.quantity, product.name, product.price)
        }
        val total = lines.sumOf { it.unitPrice * it.quantity.toBigDecimal() }
        val order = orders.place(visit, actorId.takeIf { actor.role == UserRole.WAITER }, lines, total)
        createdEvents.enqueue(OrderCreatedEvent(requireNotNull(order.idOrder), visitId, visit.clientId))
        return order
    }

    fun start(orderId: Int, actorId: Int): Order {
        val actor = findUser(actorId)
        if (actor.role != UserRole.WORKER) {
            throw VisitRejected(VisitRejection.FORBIDDEN, "Only workers can start preparing orders")
        }
        val order = orders.lockOrder(orderId) ?: throw OrderNotFoundException(orderId)
        val visitId = requireNotNull(order.visit.idVisit)
        VisitRules.requireOpen(order.visit, visitId)
        if (order.workerId != null && order.workerId != actorId) {
            throw VisitRejected(VisitRejection.CONFLICT, "Another worker is preparing this order")
        }
        if (order.workerId == null) {
            order.workerId = actorId
            events.enqueue(VisitOrderEvent(VisitOrderEventType.ORDER_PREPARING, orderId, visitId, order.visit.clientId))
        }
        return order
    }
}
