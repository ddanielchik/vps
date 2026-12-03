package ru.severnoyesiyanieback.security

import java.io.IOException
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import org.springframework.context.annotation.AnnotationConfigApplicationContext
import org.springframework.http.HttpStatus
import org.springframework.http.MediaType
import org.springframework.security.oauth2.jwt.Jwt
import org.springframework.test.web.client.MockRestServiceServer
import org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo
import org.springframework.test.web.client.response.MockRestResponseCreators.withException
import org.springframework.test.web.client.response.MockRestResponseCreators.withStatus
import org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess
import org.springframework.web.client.RestClient
import org.springframework.web.server.ResponseStatusException

class AccountDirectoryTest {
    private val builder = RestClient.builder()
    private val server = MockRestServiceServer.bindTo(builder).build()
    private val directory = AccountDirectory(builder.build())
    private val accountUrl = "http://user-service/internal/v1/users/42"

    @Test
    fun `uses the active account and its current role from the user service`() {
        server.expect(requestTo(accountUrl))
            .andRespond(withSuccess("""{"idUser":42,"role":"WAITER","status":"ACTIVE"}""", MediaType.APPLICATION_JSON))

        assertEquals(AccountAccess(42, "WAITER", "ACTIVE"), directory.activeAccount(jwt("42")))
        server.verify()
    }

    @Test
    fun `rejects an invalid or nonpositive token subject before looking up an account`() {
        for (subject in listOf("invalid", "0")) {
            assertStatus(HttpStatus.UNAUTHORIZED, subject)
        }
        server.verify()
    }

    @Test
    fun `rejects missing blocked or mismatched accounts`() {
        server.expect(requestTo(accountUrl)).andRespond(withStatus(HttpStatus.NOT_FOUND))
        server.expect(requestTo(accountUrl))
            .andRespond(withSuccess("""{"idUser":42,"role":"CLIENT","status":"BLOCKED"}""", MediaType.APPLICATION_JSON))
        server.expect(requestTo(accountUrl))
            .andRespond(withSuccess("""{"idUser":43,"role":"CLIENT","status":"ACTIVE"}""", MediaType.APPLICATION_JSON))

        repeat(3) { assertStatus(HttpStatus.FORBIDDEN) }
        server.verify()
    }

    @Test
    fun `reports user service errors as unavailable`() {
        server.expect(requestTo(accountUrl)).andRespond(withStatus(HttpStatus.INTERNAL_SERVER_ERROR))
        server.expect(requestTo(accountUrl)).andRespond(withException(IOException("connection closed")))

        repeat(2) { assertStatus(HttpStatus.SERVICE_UNAVAILABLE) }
        server.verify()
    }

    @Test
    fun `wires the account directory and two HTTP client builders`() {
        AnnotationConfigApplicationContext(AccountDirectoryConfiguration::class.java).use { context ->
            assertNotNull(context.getBean(AccountDirectory::class.java))
            assertEquals(2, context.getBeansOfType(RestClient.Builder::class.java).size)
        }
    }

    private fun assertStatus(expected: HttpStatus, subject: String = "42") {
        assertEquals(expected, assertThrows<ResponseStatusException> { directory.activeAccount(jwt(subject)) }.statusCode)
    }

    private fun jwt(subject: String): Jwt = Jwt.withTokenValue("fixture")
        .header("alg", "HS256")
        .subject(subject)
        .build()
}
