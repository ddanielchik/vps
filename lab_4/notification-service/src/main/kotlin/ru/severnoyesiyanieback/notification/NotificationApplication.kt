package ru.severnoyesiyanieback.notification

import ru.severnoyesiyanieback.notification.adapter.messaging.ORDER_CREATED_TOPIC
import ru.severnoyesiyanieback.notification.adapter.messaging.ORDER_PREPARING_TOPIC
import ru.severnoyesiyanieback.notification.adapter.messaging.VISIT_CLOSED_TOPIC
import io.swagger.v3.oas.annotations.OpenAPIDefinition
import io.swagger.v3.oas.annotations.enums.SecuritySchemeType
import io.swagger.v3.oas.annotations.security.SecurityScheme
import io.swagger.v3.oas.annotations.servers.Server
import org.apache.kafka.clients.admin.NewTopic
import org.springframework.beans.factory.annotation.Value
import org.springframework.boot.autoconfigure.SpringBootApplication
import org.springframework.boot.runApplication
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Import
import ru.severnoyesiyanieback.notification.application.NotificationService
import ru.severnoyesiyanieback.notification.application.port.NotificationStore
import ru.severnoyesiyanieback.security.AccountDirectoryConfiguration

@SpringBootApplication
@Import(AccountDirectoryConfiguration::class)
@OpenAPIDefinition(servers = [Server(url = "/")])
@SecurityScheme(name = "bearerAuth", type = SecuritySchemeType.HTTP, scheme = "bearer", bearerFormat = "JWT")
class NotificationApplication(@param:Value("\${app.kafka.replication-factor:1}") private val replicas: Short) {
    @Bean
    fun orderCreatedTopic(): NewTopic = NewTopic(ORDER_CREATED_TOPIC, 1, replicas)

    @Bean
    fun orderPreparingTopic(): NewTopic = NewTopic(ORDER_PREPARING_TOPIC, 1, replicas)

    @Bean
    fun visitClosedTopic(): NewTopic = NewTopic(VISIT_CLOSED_TOPIC, 1, replicas)

    @Bean
    fun notificationService(store: NotificationStore): NotificationService = NotificationService(store)
}

fun main(args: Array<String>) {
    runApplication<NotificationApplication>(*args)
}
