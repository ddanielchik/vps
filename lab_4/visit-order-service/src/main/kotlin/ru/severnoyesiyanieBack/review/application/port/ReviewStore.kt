package ru.severnoyesiyanieBack.review.application.port

import java.util.UUID
import ru.severnoyesiyanieBack.review.domain.Review
import ru.severnoyesiyanieBack.review.domain.ReviewVisit

interface ReviewStore {
    fun visit(visitId: Int): ReviewVisit?
    fun insert(visitId: Int, rating: Int, comment: String, photoId: UUID?): Review?
    fun recent(): List<Review>
}
