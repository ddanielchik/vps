package ru.severnoyesiyanieback.notification.application

import ru.severnoyesiyanieback.notification.application.port.NotificationStore
import ru.severnoyesiyanieback.notification.domain.Notification
import ru.severnoyesiyanieback.notification.domain.NotificationEvent
import ru.severnoyesiyanieback.notification.domain.NotificationType

class NotificationService(private val store: NotificationStore) {
    fun receive(event: NotificationEvent) = store.saveOnce(event)

    fun listFor(userId: Int, role: String): List<Notification> {
        val visibleTypes = NotificationType.entries.filter { it.isVisibleTo(role) }.toSet()
        if (visibleTypes.isEmpty()) return emptyList()
        return store.findRecent(visibleTypes, userId.takeIf { role == "CLIENT" })
    }
}
