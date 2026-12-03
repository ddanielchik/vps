package ru.severnoyesiyanieBack.review.application

import java.util.UUID
import ru.severnoyesiyanieBack.application.VisitOrderEvent
import ru.severnoyesiyanieBack.application.VisitOrderEventType
import ru.severnoyesiyanieBack.application.VisitOrderEvents
import ru.severnoyesiyanieBack.review.domain.Review
import ru.severnoyesiyanieBack.review.domain.ReviewRejected
import ru.severnoyesiyanieBack.review.domain.ReviewRejection
import ru.severnoyesiyanieBack.review.domain.ReviewVisit

interface ReviewStore {
    fun visit(visitId: Int): ReviewVisit?
    fun insert(visitId: Int, rating: Int, comment: String, photoId: UUID?): Review?
    fun recent(): List<Review>
}

fun interface ReviewPhotos {
    fun belongsTo(photoId: UUID, clientId: Int): Boolean
}

class ReviewService(private val reviews: ReviewStore, private val photos: ReviewPhotos, private val events: VisitOrderEvents) {
    fun publish(clientId: Int, role: String, visitId: Int, rating: Int, comment: String, photoId: UUID?): Review {
        if (role != "CLIENT") throw ReviewRejected(ReviewRejection.FORBIDDEN, "Only a client can leave a review")
        if (rating !in 1..5 || comment.isBlank() || comment.length > 1000) {
            throw ReviewRejected(ReviewRejection.INVALID_CONTENT, "Provide a rating from 1 to 5 and a comment of up to 1000 characters")
        }
        val visit = reviews.visit(visitId)
            ?: throw ReviewRejected(ReviewRejection.VISIT_NOT_FOUND, "Visit not found")
        if (visit.clientId != clientId) throw ReviewRejected(ReviewRejection.FORBIDDEN, "This visit belongs to another client")
        if (!visit.closed) throw ReviewRejected(ReviewRejection.VISIT_OPEN, "Close the visit before leaving a review")
        if (photoId != null && !photos.belongsTo(photoId, clientId)) {
            throw ReviewRejected(ReviewRejection.INVALID_PHOTO, "Choose a photo you uploaded")
        }
        val review = reviews.insert(visitId, rating, comment.trim(), photoId)
            ?: throw ReviewRejected(ReviewRejection.DUPLICATE, "This visit already has a review")
        if (photoId != null) {
            events.enqueue(VisitOrderEvent(VisitOrderEventType.REVIEW_PUBLISHED, review.id, visitId, clientId, photoId))
        }
        return review
    }

    fun recent(): List<Review> = reviews.recent()
}
