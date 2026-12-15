package ru.severnoyesiyanieBack.integration

import java.util.UUID
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.mockito.ArgumentMatchers
import org.mockito.Mockito
import org.springframework.http.MediaType
import org.springframework.security.oauth2.jwt.Jwt
import org.springframework.test.context.bean.override.mockito.MockitoBean
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.status
import ru.severnoyesiyanieBack.review.application.port.ReviewPhotos
import ru.severnoyesiyanieback.security.AccountAccess
import ru.severnoyesiyanieback.security.AccountDirectory

class ReviewApiIT : ApiIntegrationSupport() {
    @MockitoBean private lateinit var accounts: AccountDirectory
    @MockitoBean private lateinit var photos: ReviewPhotos

    @BeforeEach
    fun stubAccounts() {
        Mockito.doAnswer { invocation ->
            val id = requireNotNull(invocation.getArgument<Jwt>(0).subject).toInt()
            AccountAccess(id, if (id == waiterId) "WAITER" else "CLIENT", "ACTIVE")
        }.`when`(accounts).activeAccount(anyJwt())
    }

    // Mockito registers the matcher and returns null, while the Kotlin parameter is non-null.
    private fun anyJwt(): Jwt =
        ArgumentMatchers.any(Jwt::class.java) ?: Jwt.withTokenValue("unused").header("alg", "HS256").subject("1").build()

    @Test
    fun `closed visit owner can publish one public review with a photo and queue the event`() {
        val clientId = createClient()
        val visitId = createVisit(clientId)
        val photoId = UUID.randomUUID()
        close(visitId)
        Mockito.`when`(photos.belongsTo(photoId, clientId)).thenReturn(true)

        val review = json(performAs(clientId, review(visitId, photoId))
            .andExpect(status().isCreated)
            .andExpect(jsonPath("$.photoId").value(photoId.toString())))
        performAs(clientId, review(visitId)).andExpect(status().isConflict)

        mockMvc.perform(get("/api/v1/reviews"))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$[0].comment").value("Отличный бар"))
            .andExpect(jsonPath("$[0].clientId").doesNotExist())

        val queued = jdbc.queryForList(
            "SELECT file_id FROM visit_order_outbox WHERE event_type = 'REVIEW_PUBLISHED' AND entity_id = ?",
            UUID::class.java,
            review["id"].asInt()
        )
        assertThat(queued).containsExactly(photoId)
    }

    @Test
    fun `rejects open and foreign visits invalid ratings and photos owned by someone else`() {
        val clientId = createClient()
        val visitId = createVisit(clientId)
        val photoId = UUID.randomUUID()

        mockMvc.perform(review(visitId)).andExpect(status().isUnauthorized)
        performAsWaiter(review(visitId)).andExpect(status().isForbidden)
        performAs(createClient(), review(visitId)).andExpect(status().isForbidden)
        performAs(clientId, review(visitId)).andExpect(status().isConflict)
        close(visitId)
        performAs(clientId, review(visitId, rating = 6)).andExpect(status().isBadRequest)
        performAs(clientId, review(visitId, photoId)).andExpect(status().isBadRequest)
        assertThat(count("reviews")).isZero()

        performAs(clientId, review(visitId)).andExpect(status().isCreated)
        assertThat(jdbc.queryForObject(
            "SELECT COUNT(*) FROM visit_order_outbox WHERE event_type = 'REVIEW_PUBLISHED'",
            Int::class.java
        )).isZero()
    }

    private fun close(visitId: Int) {
        performAsWaiter(post("/api/v1/visits/$visitId/close")).andExpect(status().isOk)
    }

    private fun review(visitId: Int, photoId: UUID? = null, rating: Int = 5) =
        post("/api/v1/reviews").contentType(MediaType.APPLICATION_JSON).content(
            objectMapper.writeValueAsString(mapOf(
                "visitId" to visitId,
                "rating" to rating,
                "comment" to "Отличный бар",
                "photoId" to photoId
            ))
        )
}
