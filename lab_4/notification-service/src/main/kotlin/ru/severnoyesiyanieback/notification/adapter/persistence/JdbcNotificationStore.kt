package ru.severnoyesiyanieback.notification.adapter.persistence

import java.time.OffsetDateTime
import org.springframework.jdbc.core.simple.JdbcClient
import org.springframework.stereotype.Repository
import ru.severnoyesiyanieback.notification.application.port.NotificationStore
import ru.severnoyesiyanieback.notification.domain.Notification
import ru.severnoyesiyanieback.notification.domain.NotificationEvent
import ru.severnoyesiyanieback.notification.domain.NotificationType

@Repository
class JdbcNotificationStore(private val jdbc: JdbcClient) : NotificationStore {
    override fun saveOnce(event: NotificationEvent) {
        jdbc.sql(
            """INSERT INTO notifications (event_type, entity_id, visit_id, client_id)
               VALUES (:type, :entityId, :visitId, :clientId)
               ON CONFLICT (event_type, entity_id) DO NOTHING"""
        ).param("type", event.type.name)
            .param("entityId", event.entityId)
            .param("visitId", event.visitId)
            .param("clientId", event.clientId)
            .update()
    }

    override fun findRecent(types: Set<NotificationType>, clientId: Int?): List<Notification> {
        val byClient = if (clientId == null) "" else "AND client_id = :clientId"
        val query = jdbc.sql(
            """SELECT id, event_type, entity_id, visit_id, received_at
               FROM notifications WHERE event_type IN (:types) $byClient ORDER BY id DESC LIMIT 50"""
        ).param("types", types.map { it.name })
        if (clientId != null) query.param("clientId", clientId)
        return query.query { row, _ ->
            val type = NotificationType.valueOf(row.getString("event_type"))
            Notification(
                row.getLong("id"), type, type.message, row.getInt("entity_id"), row.getInt("visit_id"),
                row.getObject("received_at", OffsetDateTime::class.java).toInstant()
            )
        }.list()
    }
}
