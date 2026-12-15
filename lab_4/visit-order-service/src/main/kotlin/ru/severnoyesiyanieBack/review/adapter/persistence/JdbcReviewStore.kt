package ru.severnoyesiyanieBack.review.adapter.persistence

import java.sql.ResultSet
import java.sql.Types
import java.time.OffsetDateTime
import java.util.UUID
import org.springframework.jdbc.core.simple.JdbcClient
import org.springframework.stereotype.Repository
import ru.severnoyesiyanieBack.review.application.port.ReviewStore
import ru.severnoyesiyanieBack.review.domain.Review
import ru.severnoyesiyanieBack.review.domain.ReviewVisit

@Repository
class JdbcReviewStore(private val jdbc: JdbcClient) : ReviewStore {
    override fun visit(visitId: Int): ReviewVisit? =
        jdbc.sql("SELECT id_user, status FROM visits WHERE id_visit = :visitId").param("visitId", visitId)
            .query { row, _ -> ReviewVisit(row.getInt("id_user"), row.getString("status") == "CLOSED") }
            .optional().orElse(null)

    override fun insert(visitId: Int, rating: Int, comment: String, photoId: UUID?): Review? = jdbc.sql(
        """INSERT INTO reviews (visit_id, rating, comment, photo_id) VALUES (:visitId, :rating, :comment, :photoId)
           ON CONFLICT (visit_id) DO NOTHING RETURNING id, rating, comment, photo_id, created_at"""
    )
        .param("visitId", visitId)
        .param("rating", rating)
        .param("comment", comment)
        .param("photoId", photoId, Types.OTHER)
        .query(::mapReview).optional().orElse(null)

    override fun recent(): List<Review> =
        jdbc.sql("SELECT id, rating, comment, photo_id, created_at FROM reviews ORDER BY id DESC LIMIT 50")
            .query(::mapReview).list()

    private fun mapReview(row: ResultSet, rowNumber: Int): Review = Review(
        row.getInt("id"), row.getInt("rating"), row.getString("comment"), row.getObject("photo_id", UUID::class.java),
        row.getObject("created_at", OffsetDateTime::class.java).toInstant()
    )
}
