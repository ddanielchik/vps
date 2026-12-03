package ru.severnoyesiyanieBack.integration

import org.flywaydb.core.Flyway
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.status

class SevernoyesiyanieBackendApplicationIT : ApiIntegrationSupport() {
    @Autowired private lateinit var flyway: Flyway

    @Test
    fun `application owns visits orders reviews and their local outbox`() {
        assertEquals(listOf("1", "2", "3", "4", "5"), flyway.info().applied().map { it.version.toString() })
        assertTrue(flyway.validateWithResult().validationSuccessful)
        assertEquals(7, jdbc.queryForObject("""
            SELECT COUNT(*) FROM information_schema.tables WHERE table_schema = 'public'
            AND table_name IN ('visits', 'orders', 'order_items', 'visit_taste_preferences',
                               'reviews', 'order_created_outbox', 'visit_order_outbox')
        """.trimIndent(), Int::class.java))
        assertEquals(0, jdbc.queryForObject("""
            SELECT COUNT(*) FROM information_schema.tables WHERE table_schema = 'public'
            AND table_name IN ('users', 'menu', 'taste_tags')
        """.trimIndent(), Int::class.java))
    }

    @Test
    fun `OpenAPI shows secured public routes and keeps reference checks internal`() {
        performAsWaiter(get("/v3/api-docs"))
            .andExpect(status().isOk)
            .andExpect(jsonPath("$.paths['/api/v1/visits']").exists())
            .andExpect(jsonPath("$.paths['/api/v1/orders']").exists())
            .andExpect(jsonPath("$.paths['/api/v1/reviews'].post").exists())
            .andExpect(jsonPath("$.paths['/internal/v1/orders/references/users/{userId}']").doesNotExist())
            .andExpect(jsonPath("$.paths['/api/v1/orders/{orderId}/start'].post").exists())
            .andExpect(jsonPath("$.components.securitySchemes.bearerAuth.scheme").value("bearer"))
            .andExpect(jsonPath("$.servers[0].url").value("/"))
    }
}
