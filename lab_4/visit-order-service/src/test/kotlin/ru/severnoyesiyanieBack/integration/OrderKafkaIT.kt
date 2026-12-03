package ru.severnoyesiyanieBack.integration

import java.time.Duration
import org.apache.kafka.clients.admin.NewTopic
import org.apache.kafka.clients.consumer.ConsumerConfig
import org.apache.kafka.clients.consumer.KafkaConsumer
import org.apache.kafka.common.TopicPartition
import org.apache.kafka.common.serialization.StringDeserializer
import org.awaitility.Awaitility.await
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.TestConfiguration
import org.springframework.boot.testcontainers.service.connection.ServiceConnection
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Import
import org.springframework.http.MediaType
import org.springframework.test.context.TestPropertySource
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.status
import org.testcontainers.kafka.KafkaContainer

@Import(OrderKafkaIT.KafkaConfiguration::class)
@TestPropertySource(properties = ["app.kafka.order-events.enabled=true"])
class OrderKafkaIT : ApiIntegrationSupport() {
    @Autowired private lateinit var kafka: KafkaContainer

    @Test
    fun `creating an order through the API publishes the order and client IDs`() {
        val clientId = createClient()
        val visitId = createVisit(clientId)
        val menuItemId = createMenuItem()
        val response = json(performAs(clientId, post("/api/v1/orders").contentType(MediaType.APPLICATION_JSON)
            .content("""{"visitId":$visitId,"items":[{"menuItemId":$menuItemId,"quantity":1}]}"""))
            .andExpect(status().isCreated))
        val orderId = response["idOrder"].asInt()

        KafkaConsumer(mapOf(ConsumerConfig.BOOTSTRAP_SERVERS_CONFIG to kafka.bootstrapServers),
            StringDeserializer(), StringDeserializer()).use { consumer ->
            val partition = TopicPartition("orders.created", 0)
            consumer.assign(listOf(partition))
            consumer.seekToBeginning(listOf(partition))
            val message = consumer.poll(Duration.ofSeconds(20)).single()
            val event = objectMapper.readTree(message.value())

            assertEquals(orderId.toString(), message.key())
            assertEquals(orderId, event["orderId"].asInt())
            assertEquals(visitId, event["visitId"].asInt())
            assertEquals(clientId, event["clientId"].asInt())
        }
        await().atMost(Duration.ofSeconds(10)).untilAsserted {
            assertEquals(0, count("order_created_outbox"))
        }
        assertEquals(1, count("orders"))
    }

    @TestConfiguration(proxyBeanMethods = false)
    class KafkaConfiguration {
        @Bean
        @ServiceConnection
        fun kafka(): KafkaContainer = KafkaContainer("apache/kafka:4.4.0")

        @Bean
        fun orderCreatedTopic(): NewTopic = NewTopic("orders.created", 1, 1)
    }
}
