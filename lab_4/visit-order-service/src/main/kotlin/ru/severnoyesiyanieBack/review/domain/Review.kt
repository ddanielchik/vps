package ru.severnoyesiyanieBack.review.domain

import java.time.Instant
import java.util.UUID

data class Review(val id: Int, val rating: Int, val comment: String, val photoId: UUID?, val createdAt: Instant)
data class ReviewVisit(val clientId: Int, val closed: Boolean)

enum class ReviewRejection { FORBIDDEN, VISIT_NOT_FOUND, VISIT_OPEN, DUPLICATE, INVALID_PHOTO, INVALID_CONTENT }
class ReviewRejected(val reason: ReviewRejection, message: String) : RuntimeException(message)
