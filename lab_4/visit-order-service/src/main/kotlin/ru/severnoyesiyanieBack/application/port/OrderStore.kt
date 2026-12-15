package ru.severnoyesiyanieBack.application.port

import java.math.BigDecimal
import ru.severnoyesiyanieBack.application.OrderState
import ru.severnoyesiyanieBack.application.PricedOrderLine
import ru.severnoyesiyanieBack.domain.VisitState

interface OrderStore<Visit : VisitState, Order : OrderState> {
    fun findVisit(id: Int): Visit?
    fun place(visit: Visit, waiterId: Int?, lines: List<PricedOrderLine>, total: BigDecimal): Order
    fun lockOrder(id: Int): Order?
}
