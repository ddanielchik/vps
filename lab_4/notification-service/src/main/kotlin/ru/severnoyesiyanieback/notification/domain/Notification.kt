package ru.severnoyesiyanieback.notification.domain

import java.time.Instant

enum class NotificationType(val message: String, private val staffRoles: Set<String>) {
    ORDER_CREATED("Заказ принят", setOf("WAITER", "WORKER")),
    ORDER_PREPARING("Заказ начали готовить", setOf("WAITER")),
    VISIT_CLOSED("Визит закрыт", setOf("WAITER"));

    fun isVisibleTo(role: String): Boolean = role == "CLIENT" || role in staffRoles
}

data class NotificationEvent(val type: NotificationType, val entityId: Int, val visitId: Int, val clientId: Int)

data class Notification(
    val id: Long,
    val type: NotificationType,
    val message: String,
    val entityId: Int,
    val visitId: Int,
    val receivedAt: Instant
)
