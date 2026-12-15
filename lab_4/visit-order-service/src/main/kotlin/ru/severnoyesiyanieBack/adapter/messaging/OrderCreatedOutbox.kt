package ru.severnoyesiyanieBack.adapter.messaging

import java.sql.Types
import java.util.UUID
import org.springframework.jdbc.core.simple.JdbcClient
import org.springframework.stereotype.Repository
import ru.severnoyesiyanieBack.application.OrderCreatedEvent
import ru.severnoyesiyanieBack.application.VisitOrderEvent
import ru.severnoyesiyanieBack.application.VisitOrderEventType
import ru.severnoyesiyanieBack.application.port.VisitOrderEvents
import ru.severnoyesiyanieBack.application.port.OrderCreatedEvents

@Repository
class OrderCreatedOutbox(private val jdbc: JdbcClient) : OrderCreatedEvents, VisitOrderEvents {
    override fun enqueue(event: OrderCreatedEvent) {
        jdbc.sql(
            "INSERT INTO order_created_outbox (order_id, visit_id, client_id) VALUES (:orderId, :visitId, :clientId)"
        )
            .param("orderId", event.orderId)
            .param("visitId", event.visitId)
            .param("clientId", event.clientId)
            .update()
    }

    fun pendingEvents(): List<OrderCreatedEvent> = jdbc.sql(
        "SELECT order_id, visit_id, client_id FROM order_created_outbox ORDER BY order_id LIMIT 10"
    )
        .query { row, _ ->
            OrderCreatedEvent(row.getInt("order_id"), row.getInt("visit_id"), row.getInt("client_id"))
        }
        .list()

    fun markPublished(orderId: Int) {
        jdbc.sql("DELETE FROM order_created_outbox WHERE order_id = :orderId")
            .param("orderId", orderId)
            .update()
    }

    override fun enqueue(event: VisitOrderEvent) {
        jdbc.sql(
            """INSERT INTO visit_order_outbox (event_type, entity_id, visit_id, client_id, file_id)
               VALUES (:type, :entityId, :visitId, :clientId, :fileId)
               ON CONFLICT (event_type, entity_id) DO NOTHING"""
        )
            .param("type", event.type.name)
            .param("entityId", event.entityId)
            .param("visitId", event.visitId)
            .param("clientId", event.clientId)
            .param("fileId", event.fileId, Types.OTHER)
            .update()
    }

    fun pendingVisitOrderEvents(): List<PendingVisitOrderEvent> = jdbc.sql(
        "SELECT id, event_type, entity_id, visit_id, client_id, file_id FROM visit_order_outbox ORDER BY id LIMIT 10"
    )
        .query { row, _ ->
            PendingVisitOrderEvent(
                row.getLong("id"),
                VisitOrderEvent(
                    VisitOrderEventType.valueOf(row.getString("event_type")),
                    row.getInt("entity_id"), row.getInt("visit_id"), row.getInt("client_id"),
                    row.getObject("file_id", UUID::class.java)
                )
            )
        }
        .list()

    fun markVisitOrderEventPublished(id: Long) {
        jdbc.sql("DELETE FROM visit_order_outbox WHERE id = :id").param("id", id).update()
    }
}

data class PendingVisitOrderEvent(val id: Long, val event: VisitOrderEvent)
