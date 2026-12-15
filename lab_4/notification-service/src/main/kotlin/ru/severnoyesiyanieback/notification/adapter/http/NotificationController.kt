package ru.severnoyesiyanieback.notification.adapter.http

import io.swagger.v3.oas.annotations.security.SecurityRequirement
import org.springframework.security.core.annotation.AuthenticationPrincipal
import org.springframework.security.oauth2.jwt.Jwt
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.RestController
import ru.severnoyesiyanieback.notification.application.NotificationService
import ru.severnoyesiyanieback.notification.domain.Notification
import ru.severnoyesiyanieback.security.AccountDirectory

@RestController
@SecurityRequirement(name = "bearerAuth")
class NotificationController(private val notifications: NotificationService, private val accounts: AccountDirectory) {
    @GetMapping("/api/v1/notifications")
    fun getNotifications(@AuthenticationPrincipal jwt: Jwt): List<Notification> {
        val account = accounts.activeAccount(jwt)
        return notifications.listFor(account.idUser, account.role)
    }
}
