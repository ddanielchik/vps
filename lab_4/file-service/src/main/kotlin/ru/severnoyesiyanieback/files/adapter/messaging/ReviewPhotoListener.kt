package ru.severnoyesiyanieback.files.adapter.messaging

import java.util.UUID
import org.springframework.kafka.annotation.KafkaListener
import org.springframework.stereotype.Component
import ru.severnoyesiyanieback.files.application.PhotoService
import tools.jackson.databind.ObjectMapper

const val REVIEW_PUBLISHED_TOPIC = "reviews.published"

@Component
class ReviewPhotoListener(private val objectMapper: ObjectMapper, private val photos: PhotoService) {
    @KafkaListener(topics = [REVIEW_PUBLISHED_TOPIC])
    fun receive(payload: String) {
        val event = objectMapper.readTree(payload)
        val fileId = UUID.fromString(event.required("fileId").asString())
        photos.publish(fileId, event.required("clientId").asInt())
    }
}
