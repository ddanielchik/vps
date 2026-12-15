package ru.severnoyesiyanieback.notification.application.port

import ru.severnoyesiyanieback.notification.domain.Notification
import ru.severnoyesiyanieback.notification.domain.NotificationEvent
import ru.severnoyesiyanieback.notification.domain.NotificationType

interface NotificationStore {
    fun saveOnce(event: NotificationEvent)
    fun findRecent(types: Set<NotificationType>, clientId: Int?): List<Notification>
}
