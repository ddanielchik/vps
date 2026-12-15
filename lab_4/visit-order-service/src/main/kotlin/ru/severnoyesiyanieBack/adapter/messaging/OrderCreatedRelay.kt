package ru.severnoyesiyanieBack.adapter.messaging

import java.util.concurrent.TimeUnit
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty
import org.springframework.kafka.core.KafkaTemplate
import org.springframework.scheduling.annotation.Scheduled
import org.springframework.stereotype.Component
import ru.severnoyesiyanieBack.application.VisitOrderEventType
import tools.jackson.databind.ObjectMapper

@Component
@ConditionalOnProperty(name = ["app.kafka.order-events.enabled"], havingValue = "true")
class OrderCreatedRelay(
    private val outbox: OrderCreatedOutbox,
    private val kafka: KafkaTemplate<String, String>,
    private val objectMapper: ObjectMapper
) {
    @Scheduled(fixedDelay = 1000)
    fun publishPendingEvents() {
        for (event in outbox.pendingEvents()) {
            publish("orders.created", event.orderId, event)
            outbox.markPublished(event.orderId)
        }
        for (pending in outbox.pendingVisitOrderEvents()) {
            val topic = when (pending.event.type) {
                VisitOrderEventType.ORDER_PREPARING -> "orders.preparing"
                VisitOrderEventType.VISIT_CLOSED -> "visits.closed"
                VisitOrderEventType.REVIEW_PUBLISHED -> "reviews.published"
            }
            publish(topic, pending.event.entityId, pending.event)
            outbox.markVisitOrderEventPublished(pending.id)
        }
    }

    private fun publish(topic: String, key: Int, event: Any) {
        kafka.send(topic, key.toString(), objectMapper.writeValueAsString(event)).get(5, TimeUnit.SECONDS)
    }
}
