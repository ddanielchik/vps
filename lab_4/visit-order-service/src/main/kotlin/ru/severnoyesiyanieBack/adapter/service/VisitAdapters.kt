package ru.severnoyesiyanieBack.adapter.service

import java.math.BigDecimal
import org.springframework.http.HttpStatus
import org.springframework.web.server.ResponseStatusException
import ru.severnoyesiyanieBack.application.port.OrderStore
import ru.severnoyesiyanieBack.application.PricedOrderLine
import ru.severnoyesiyanieBack.application.port.VisitStore
import ru.severnoyesiyanieBack.domain.VisitActor
import ru.severnoyesiyanieBack.domain.VisitRejected
import ru.severnoyesiyanieBack.domain.VisitRejection
import ru.severnoyesiyanieBack.adapter.http.dto.UserResponse
import ru.severnoyesiyanieBack.adapter.persistence.entity.Order
import ru.severnoyesiyanieBack.adapter.persistence.entity.OrderItem
import ru.severnoyesiyanieBack.adapter.persistence.entity.Visit
import ru.severnoyesiyanieBack.adapter.persistence.OrderRepository
import ru.severnoyesiyanieBack.adapter.persistence.VisitRepository

internal fun UserResponse.actor() = VisitActor(idUser, role, status)

internal inline fun <T> visitAction(action: () -> T): T = try {
    action()
} catch (exception: VisitRejected) {
    val status = when (exception.reason) {
        VisitRejection.FORBIDDEN -> HttpStatus.FORBIDDEN
        VisitRejection.CONFLICT -> HttpStatus.CONFLICT
        VisitRejection.INVALID_PAGE -> HttpStatus.BAD_REQUEST
    }
    throw ResponseStatusException(status, exception.message, exception)
}

internal class JpaVisitStore(private val visits: VisitRepository) : VisitStore<Visit> {
    override fun find(id: Int): Visit? = visits.findById(id).orElse(null)
    override fun newVisit(clientId: Int, tableNumber: Int?): Visit = Visit(clientId = clientId, tableNumber = tableNumber)
    override fun save(visit: Visit): Visit = visits.save(visit)
}

internal class JpaOrderStore(
    private val visits: VisitRepository,
    private val orders: OrderRepository
) : OrderStore<Visit, Order> {
    override fun findVisit(id: Int): Visit? = visits.findById(id).orElse(null)

    override fun place(visit: Visit, waiterId: Int?, lines: List<PricedOrderLine>, total: BigDecimal): Order {
        val order = Order(visit = visit, waiterId = waiterId, totalAmount = total)
        order.items = lines.map { line ->
            OrderItem(
                order = order,
                menuItemId = line.menuItemId,
                menuItemName = line.name,
                unitPrice = line.unitPrice,
                quantity = line.quantity
            )
        }.toMutableList()
        return orders.save(order)
    }

    override fun lockOrder(id: Int): Order? = orders.findLockedByIdOrder(id)
}
