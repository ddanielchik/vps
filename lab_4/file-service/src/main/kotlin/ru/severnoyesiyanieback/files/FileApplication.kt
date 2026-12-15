package ru.severnoyesiyanieback.files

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
import ru.severnoyesiyanieback.files.adapter.messaging.REVIEW_PUBLISHED_TOPIC
import ru.severnoyesiyanieback.files.application.PhotoService
import ru.severnoyesiyanieback.files.application.port.PhotoStorage
import ru.severnoyesiyanieback.security.AccountDirectoryConfiguration

@SpringBootApplication
@Import(AccountDirectoryConfiguration::class)
@OpenAPIDefinition(servers = [Server(url = "/")])
@SecurityScheme(name = "bearerAuth", type = SecuritySchemeType.HTTP, scheme = "bearer", bearerFormat = "JWT")
class FileApplication {
    @Bean
    fun photoService(storage: PhotoStorage) = PhotoService(storage)

    @Bean
    fun reviewPublishedTopic(@Value("\${app.kafka.replication-factor}") replicas: Short): NewTopic =
        NewTopic(REVIEW_PUBLISHED_TOPIC, 1, replicas)
}

fun main(args: Array<String>) {
    runApplication<FileApplication>(*args)
}
