package ru.severnoyesiyanieBack.application

import java.util.UUID

enum class VisitOrderEventType { ORDER_PREPARING, VISIT_CLOSED, REVIEW_PUBLISHED }

data class VisitOrderEvent(
    val type: VisitOrderEventType,
    val entityId: Int,
    val visitId: Int,
    val clientId: Int,
    val fileId: UUID? = null
)

fun interface VisitOrderEvents {
    fun enqueue(event: VisitOrderEvent)
}
