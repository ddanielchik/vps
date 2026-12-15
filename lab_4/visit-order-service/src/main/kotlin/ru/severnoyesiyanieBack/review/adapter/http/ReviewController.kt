package ru.severnoyesiyanieBack.review.adapter.http

import io.swagger.v3.oas.annotations.security.SecurityRequirement
import jakarta.validation.Valid
import jakarta.validation.constraints.Max
import jakarta.validation.constraints.Min
import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.Positive
import jakarta.validation.constraints.Size
import java.util.UUID
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.security.core.annotation.AuthenticationPrincipal
import org.springframework.security.oauth2.jwt.Jwt
import org.springframework.transaction.annotation.Transactional
import org.springframework.web.bind.annotation.ExceptionHandler
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.ResponseStatus
import org.springframework.web.bind.annotation.RestController
import ru.severnoyesiyanieBack.review.application.ReviewService
import ru.severnoyesiyanieBack.review.domain.Review
import ru.severnoyesiyanieBack.review.domain.ReviewRejected
import ru.severnoyesiyanieBack.review.domain.ReviewRejection
import ru.severnoyesiyanieback.security.AccountDirectory

data class CreateReviewRequest(
    @field:Positive val visitId: Int,
    @field:Min(1) @field:Max(5) val rating: Int,
    @field:NotBlank @field:Size(max = 1000) val comment: String,
    val photoId: UUID? = null
)

@RestController
@RequestMapping("/api/v1/reviews")
class ReviewController(private val reviews: ReviewService, private val accounts: AccountDirectory) {
    @GetMapping
    fun list(): List<Review> = reviews.recent()

    @Transactional
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @SecurityRequirement(name = "bearerAuth")
    fun create(@Valid @RequestBody request: CreateReviewRequest, @AuthenticationPrincipal jwt: Jwt): Review {
        val account = accounts.activeAccount(jwt)
        return reviews.publish(account.idUser, account.role, request.visitId, request.rating, request.comment, request.photoId)
    }

    @ExceptionHandler(ReviewRejected::class)
    fun rejection(exception: ReviewRejected): ResponseEntity<Map<String, String?>> {
        val status = when (exception.reason) {
            ReviewRejection.FORBIDDEN -> HttpStatus.FORBIDDEN
            ReviewRejection.VISIT_NOT_FOUND -> HttpStatus.NOT_FOUND
            ReviewRejection.VISIT_OPEN, ReviewRejection.DUPLICATE -> HttpStatus.CONFLICT
            ReviewRejection.INVALID_PHOTO, ReviewRejection.INVALID_CONTENT -> HttpStatus.BAD_REQUEST
        }
        return ResponseEntity.status(status).body(mapOf("message" to exception.message))
    }
}
