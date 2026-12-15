package ru.severnoyesiyanieBack.adapter.service

import org.springframework.data.domain.Page
import org.springframework.data.domain.PageRequest
import org.springframework.data.domain.Sort
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import ru.severnoyesiyanieBack.application.port.OrderCreatedEvents
import ru.severnoyesiyanieBack.application.OrderWorkflow
import ru.severnoyesiyanieBack.application.ProductPrice
import ru.severnoyesiyanieBack.application.RequestedOrderLine
import ru.severnoyesiyanieBack.application.port.VisitOrderEvents
import ru.severnoyesiyanieBack.adapter.client.MenuClient
import ru.severnoyesiyanieBack.adapter.client.UserClient
import ru.severnoyesiyanieBack.adapter.client.awaitResponse
import ru.severnoyesiyanieBack.adapter.client.getActiveUser
import ru.severnoyesiyanieBack.domain.VisitRules
import ru.severnoyesiyanieBack.adapter.http.dto.CreateOrderRequest
import ru.severnoyesiyanieBack.adapter.http.dto.OrderItemResponse
import ru.severnoyesiyanieBack.adapter.http.dto.OrderResponse
import ru.severnoyesiyanieBack.adapter.persistence.entity.Order
import ru.severnoyesiyanieBack.domain.exception.OrderNotFoundException
import ru.severnoyesiyanieBack.adapter.persistence.OrderRepository
import ru.severnoyesiyanieBack.adapter.persistence.VisitRepository

@Service
class OrderService(
    private val orderRepository: OrderRepository,
    private val visitRepository: VisitRepository,
    private val userClient: UserClient,
    private val menuClient: MenuClient,
    orderCreatedEvents: OrderCreatedEvents,
    visitOrderEvents: VisitOrderEvents = VisitOrderEvents { }
) {
    private val workflow = OrderWorkflow(
        JpaOrderStore(visitRepository, orderRepository),
        { userId -> userClient.getActiveUser(userId).actor() },
        { menuItemId -> menuClient.getMenuItem(menuItemId).awaitResponse().let { ProductPrice(it.name, it.price) } },
        orderCreatedEvents,
        visitOrderEvents
    )

    @Transactional(readOnly = true)
    fun isUserInUse(id: Int): Boolean =
        visitRepository.existsByClientId(id) || orderRepository.existsByWaiterIdOrWorkerId(id, id)

    @Transactional(readOnly = true)
    fun hasMenuItemsWithoutName(id: Int): Boolean = orderRepository.hasItemsWithoutName(id)

    @Transactional
    fun createOrder(request: CreateOrderRequest, currentUserId: Int): OrderResponse = visitAction {
        val lines = request.items.map { RequestedOrderLine(it.menuItemId, it.quantity) }
        toResponse(workflow.place(request.visitId, lines, currentUserId))
    }

    @Transactional
    fun getOrderById(orderId: Int, currentUserId: Int): OrderResponse = visitAction {
        val actor = userClient.getActiveUser(currentUserId).actor()
        val order = orderRepository.findById(orderId).orElseThrow { OrderNotFoundException(orderId) }
        VisitRules.requireVisitAccess(order.visit, VisitRules.ownVisitsOnly(actor))
        toReadableResponse(order)
    }

    @Transactional
    fun getOrders(currentUserId: Int, page: Int, size: Int): Page<OrderResponse> = visitAction {
        val actor = userClient.getActiveUser(currentUserId).actor()
        VisitRules.requireValidPage(page)
        val pageable = PageRequest.of(page, size.coerceIn(1, 50), Sort.by("idOrder").descending())
        val clientId = VisitRules.ownVisitsOnly(actor)
        val orders = if (clientId == null) orderRepository.findAll(pageable)
            else orderRepository.findByVisitClientId(clientId, pageable)
        orders.map(::toReadableResponse)
    }

    @Transactional
    fun startPreparingOrder(orderId: Int, currentUserId: Int): OrderResponse =
        visitAction { toReadableResponse(workflow.start(orderId, currentUserId)) }

    private fun toReadableResponse(order: Order): OrderResponse {
        val itemsWithoutName = order.items.filter { item -> item.menuItemName == null }
        val namesByMenuItemId = itemsWithoutName.map { item -> item.menuItemId }.distinct()
            .associateWith { menuItemId -> menuClient.getMenuItem(menuItemId).awaitResponse().name }
        itemsWithoutName.forEach { item -> item.menuItemName = namesByMenuItemId.getValue(item.menuItemId) }
        return toResponse(order)
    }

    private fun toResponse(order: Order) = OrderResponse.Builder()
        .idOrder(requireNotNull(order.idOrder))
        .visitId(requireNotNull(order.visit.idVisit))
        .waiterId(order.waiterId)
        .workerId(order.workerId)
        .items(order.items.map { item ->
            OrderItemResponse.Builder()
                .menuItemId(item.menuItemId)
                .name(requireNotNull(item.menuItemName))
                .quantity(item.quantity)
                .unitPrice(item.unitPrice)
                .subtotal(item.unitPrice * item.quantity.toBigDecimal())
                .build()
        })
        .totalAmount(order.totalAmount)
        .createdAt(order.createdAt)
        .build()
}
