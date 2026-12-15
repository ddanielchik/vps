package ru.severnoyesiyanieBack.messaging

import ru.severnoyesiyanieBack.adapter.messaging.OrderCreatedOutbox
import ru.severnoyesiyanieBack.adapter.messaging.OrderCreatedRelay
import java.util.concurrent.CompletableFuture
import java.util.concurrent.ExecutionException
import org.apache.kafka.clients.producer.ProducerRecord
import org.apache.kafka.clients.producer.RecordMetadata
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import org.mockito.Mockito.mock
import org.mockito.Mockito.never
import org.mockito.Mockito.verify
import org.mockito.Mockito.`when`
import org.springframework.kafka.core.KafkaTemplate
import org.springframework.kafka.support.SendResult
import ru.severnoyesiyanieBack.application.OrderCreatedEvent
import tools.jackson.databind.json.JsonMapper

class OrderCreatedRelayTest {
    @Test
    fun `retains a failed publication and only removes it after Kafka confirms the retry`() {
        val outbox = mock(OrderCreatedOutbox::class.java)
        @Suppress("UNCHECKED_CAST")
        val kafka = mock(KafkaTemplate::class.java) as KafkaTemplate<String, String>
        val mapper = JsonMapper.builder().build()
        val relay = OrderCreatedRelay(outbox, kafka, mapper)
        val event = OrderCreatedEvent(orderId = 21, visitId = 5, clientId = 8)
        val payload = mapper.writeValueAsString(event)
        val confirmed = SendResult(ProducerRecord("orders.created", "21", payload), mock(RecordMetadata::class.java))
        `when`(outbox.pendingEvents()).thenReturn(listOf(event))
        `when`(kafka.send("orders.created", "21", payload))
            .thenReturn(CompletableFuture.failedFuture(IllegalStateException("Broker unavailable")))
            .thenReturn(CompletableFuture.completedFuture(confirmed))

        assertThrows<ExecutionException> { relay.publishPendingEvents() }
        verify(outbox, never()).markPublished(event.orderId)

        relay.publishPendingEvents()
        verify(outbox).markPublished(event.orderId)
    }
}
