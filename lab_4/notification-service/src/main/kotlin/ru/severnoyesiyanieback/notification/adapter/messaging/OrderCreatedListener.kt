package ru.severnoyesiyanieback.notification.adapter.messaging

import org.slf4j.LoggerFactory
import org.springframework.kafka.annotation.KafkaListener
import org.springframework.kafka.support.KafkaHeaders
import org.springframework.messaging.handler.annotation.Header
import org.springframework.stereotype.Component
import ru.severnoyesiyanieback.notification.application.NotificationService
import ru.severnoyesiyanieback.notification.domain.NotificationEvent
import ru.severnoyesiyanieback.notification.domain.NotificationType
import tools.jackson.databind.ObjectMapper

internal const val ORDER_CREATED_TOPIC = "orders.created"
internal const val ORDER_PREPARING_TOPIC = "orders.preparing"
internal const val VISIT_CLOSED_TOPIC = "visits.closed"

@Component
class OrderCreatedListener(private val objectMapper: ObjectMapper, private val notifications: NotificationService) {
    private val logger = LoggerFactory.getLogger(javaClass)

    @KafkaListener(topics = [ORDER_CREATED_TOPIC, ORDER_PREPARING_TOPIC, VISIT_CLOSED_TOPIC])
    fun receive(payload: String, @Header(KafkaHeaders.RECEIVED_TOPIC) topic: String) {
        val event = objectMapper.readTree(payload)
        val type = when (topic) {
            ORDER_CREATED_TOPIC -> NotificationType.ORDER_CREATED
            ORDER_PREPARING_TOPIC -> NotificationType.ORDER_PREPARING
            VISIT_CLOSED_TOPIC -> NotificationType.VISIT_CLOSED
            else -> error("Unsupported notification topic: $topic")
        }
        val entityId = event.required(if (type == NotificationType.ORDER_CREATED) "orderId" else "entityId").asInt()
        val visitId = event.required("visitId").asInt()
        val clientId = event.required("clientId").asInt()
        notifications.receive(NotificationEvent(type, entityId, visitId, clientId))
        if (type == NotificationType.ORDER_CREATED) {
            logger.info("Received OrderCreated: orderId={}, visitId={}, clientId={}", entityId, visitId, clientId)
        }
    }
}
