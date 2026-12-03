package ru.severnoyesiyanieback.files

import java.nio.file.Path
import java.time.Duration
import java.time.Instant
import java.util.Base64
import java.util.concurrent.TimeUnit
import org.awaitility.Awaitility.await
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import org.mockito.ArgumentMatchers
import org.mockito.Mockito
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.test.context.TestConfiguration
import org.springframework.boot.testcontainers.service.connection.ServiceConnection
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Import
import org.springframework.http.HttpHeaders
import org.springframework.kafka.core.KafkaTemplate
import org.springframework.mock.web.MockMultipartFile
import org.springframework.security.oauth2.jose.jws.MacAlgorithm
import org.springframework.security.oauth2.jwt.JwsHeader
import org.springframework.security.oauth2.jwt.Jwt
import org.springframework.security.oauth2.jwt.JwtClaimsSet
import org.springframework.security.oauth2.jwt.JwtEncoderParameters
import org.springframework.test.context.DynamicPropertyRegistry
import org.springframework.test.context.DynamicPropertySource
import org.springframework.test.context.bean.override.mockito.MockitoBean
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.content
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.status
import org.testcontainers.kafka.KafkaContainer
import ru.severnoyesiyanieback.files.adapter.REVIEW_PUBLISHED_TOPIC
import ru.severnoyesiyanieback.security.AccountAccess
import ru.severnoyesiyanieback.security.AccountDirectory
import ru.severnoyesiyanieback.security.JWT_ISSUER
import ru.severnoyesiyanieback.security.JwtKeys
import tools.jackson.databind.ObjectMapper

private const val TEST_SECRET = "0123456789abcdef0123456789abcdef0123456789abcdef0123456789abcdef"
private const val FILES = "/api/v1/files"

@SpringBootTest(properties = [
    "spring.config.name=application-test",
    "spring.cloud.config.enabled=false",
    "eureka.client.enabled=false",
    "spring.kafka.consumer.group-id=file-service-it",
    "spring.kafka.consumer.auto-offset-reset=earliest",
    "app.jwt.secret=$TEST_SECRET",
    "app.kafka.replication-factor=1"
])
@AutoConfigureMockMvc
@Import(PhotoApiIT.KafkaConfiguration::class)
class PhotoApiIT {
    @Autowired private lateinit var mvc: MockMvc
    @Autowired private lateinit var producer: KafkaTemplate<String, String>
    @Autowired private lateinit var mapper: ObjectMapper
    @MockitoBean private lateinit var accounts: AccountDirectory

    // Mockito registers the matcher and returns null, while the Kotlin parameter is non-null.
    private fun anyJwt(): Jwt =
        ArgumentMatchers.any(Jwt::class.java) ?: Jwt.withTokenValue("unused").header("alg", "HS256").subject("1").build()

    @Test
    fun `owner can download a private upload and guests can download after Kafka publication`() {
        stubAccounts()
        val png = Base64.getDecoder().decode(
            "iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwCAAAAC0lEQVR42mP8/x8AAwMCAO+a0u8AAAAASUVORK5CYII="
        )
        val upload = MockMultipartFile("file", "review.png", "image/png", png)
        val response = mvc.perform(multipart(FILES).file(upload).header(HttpHeaders.AUTHORIZATION, authorization(8)))
            .andExpect(status().isCreated)
            .andExpect(jsonPath("$.name").value("review.png"))
            .andExpect(jsonPath("$.mediaType").value("image/png"))
            .andReturn().response

        val id = requireNotNull(mapper.readTree(response.contentAsByteArray).required("id").asString())
        val url = "$FILES/$id"
        mvc.perform(get(url)).andExpect(status().isNotFound)
        mvc.perform(get(url).header(HttpHeaders.AUTHORIZATION, authorization(9))).andExpect(status().isNotFound)
        mvc.perform(get(url).header(HttpHeaders.AUTHORIZATION, authorization(8)))
            .andExpect(status().isOk).andExpect(content().bytes(png))
        mvc.perform(get("/internal/v1/files/$id")).andExpect(jsonPath("$.ownerId").value(8))

        val event = """{"fileId":"$id","clientId":8}"""
        producer.send(REVIEW_PUBLISHED_TOPIC, id, event).get(10, TimeUnit.SECONDS)
        await().atMost(Duration.ofSeconds(30)).untilAsserted {
            mvc.perform(get(url)).andExpect(status().isOk)
                .andExpect(content().contentType("image/png")).andExpect(content().bytes(png))
        }
    }

    @Test
    fun `requires a client and rejects unsupported file contents`() {
        stubAccounts()
        val file = MockMultipartFile("file", "invalid.png", "image/png", "plain text".toByteArray())
        mvc.perform(multipart(FILES).file(file)).andExpect(status().isUnauthorized)
        mvc.perform(multipart(FILES).file(file).header(HttpHeaders.AUTHORIZATION, authorization(11)))
            .andExpect(status().isForbidden)
        mvc.perform(multipart(FILES).file(file).header(HttpHeaders.AUTHORIZATION, authorization(8)))
            .andExpect(status().isBadRequest)
    }

    private fun stubAccounts() {
        Mockito.doAnswer { invocation ->
            val id = requireNotNull(invocation.getArgument<Jwt>(0).subject).toInt()
            AccountAccess(id, if (id == 11) "WAITER" else "CLIENT", "ACTIVE")
        }.`when`(accounts).activeAccount(anyJwt())
    }

    private fun authorization(id: Int): String {
        val now = Instant.now()
        val claims = JwtClaimsSet.builder().issuer(JWT_ISSUER).subject(id.toString())
            .issuedAt(now).expiresAt(now.plusSeconds(60)).build()
        val token = JwtKeys(TEST_SECRET).encoder()
            .encode(JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(), claims)).tokenValue
        return "Bearer $token"
    }

    @TestConfiguration(proxyBeanMethods = false)
    class KafkaConfiguration {
        @Bean
        @ServiceConnection
        fun kafka(): KafkaContainer = KafkaContainer("apache/kafka:4.4.0")
            .withStartupTimeout(Duration.ofMinutes(2))
    }

    companion object {
        @JvmField @TempDir
        var storage: Path? = null

        @JvmStatic
        @DynamicPropertySource
        fun storagePath(registry: DynamicPropertyRegistry) {
            registry.add("app.file-storage") { requireNotNull(storage).toString() }
        }
    }
}
