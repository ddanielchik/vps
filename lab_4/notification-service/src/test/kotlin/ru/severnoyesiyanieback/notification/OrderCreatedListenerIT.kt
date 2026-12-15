package ru.severnoyesiyanieback.notification

import ru.severnoyesiyanieback.notification.adapter.messaging.ORDER_CREATED_TOPIC
import ru.severnoyesiyanieback.notification.adapter.messaging.ORDER_PREPARING_TOPIC
import ru.severnoyesiyanieback.notification.adapter.messaging.VISIT_CLOSED_TOPIC
import java.time.Duration
import java.time.Instant
import java.util.concurrent.TimeUnit
import org.assertj.core.api.Assertions.assertThat
import org.awaitility.Awaitility.await
import org.hamcrest.Matchers.containsInAnyOrder
import org.hamcrest.Matchers.everyItem
import org.hamcrest.Matchers.`is`
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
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
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.kafka.core.KafkaTemplate
import org.springframework.security.oauth2.jose.jws.MacAlgorithm
import org.springframework.security.oauth2.jwt.JwsHeader
import org.springframework.security.oauth2.jwt.Jwt
import org.springframework.security.oauth2.jwt.JwtClaimsSet
import org.springframework.security.oauth2.jwt.JwtEncoderParameters
import org.springframework.test.context.bean.override.mockito.MockitoBean
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.status
import org.testcontainers.kafka.KafkaContainer
import org.testcontainers.postgresql.PostgreSQLContainer
import ru.severnoyesiyanieback.security.AccountAccess
import ru.severnoyesiyanieback.security.AccountDirectory
import ru.severnoyesiyanieback.security.JWT_ISSUER
import ru.severnoyesiyanieback.security.JwtKeys

private const val TEST_SECRET = "0123456789abcdef0123456789abcdef0123456789abcdef0123456789abcdef"

@SpringBootTest(properties = [
    "spring.cloud.config.enabled=false",
    "eureka.client.enabled=false",
    "app.jwt.secret=$TEST_SECRET",
    "app.kafka.replication-factor=1"
])
@AutoConfigureMockMvc
@Import(OrderCreatedListenerIT.Containers::class)
class OrderCreatedListenerIT {
    @Autowired private lateinit var producer: KafkaTemplate<String, String>
    @Autowired private lateinit var jdbc: JdbcTemplate
    @Autowired private lateinit var mvc: MockMvc
    @MockitoBean private lateinit var accounts: AccountDirectory

    @BeforeEach
    fun stubAccounts() {
        Mockito.doAnswer { invocation ->
            val id = requireNotNull(invocation.getArgument<Jwt>(0).subject).toInt()
            val role = when (id) {
                11 -> "WAITER"
                12 -> "WORKER"
                13 -> "LORD"
                else -> "CLIENT"
            }
            AccountAccess(id, role, "ACTIVE")
        }.`when`(accounts).activeAccount(anyJwt())
    }

    // Mockito registers the matcher and returns null, while the Kotlin parameter is non-null.
    private fun anyJwt(): Jwt =
        ArgumentMatchers.any(Jwt::class.java) ?: Jwt.withTokenValue("unused").header("alg", "HS256").subject("1").build()

    @Test
    fun `stores each event once and exposes only notifications allowed by role and visit owner`() {
        val created = """{"orderId":21,"visitId":5,"clientId":8}"""
        send(ORDER_CREATED_TOPIC, "21", created)
        send(ORDER_CREATED_TOPIC, "21", created)
        send(ORDER_CREATED_TOPIC, "22", """{"orderId":22,"visitId":6,"clientId":9}""")
        send(ORDER_PREPARING_TOPIC, "21", """{"entityId":21,"visitId":5,"clientId":8}""")
        send(VISIT_CLOSED_TOPIC, "5", """{"entityId":5,"visitId":5,"clientId":8}""")

        await().atMost(Duration.ofSeconds(30)).untilAsserted {
            assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM notifications", Int::class.java)).isEqualTo(4)
        }

        notificationsAs(8)
            .andExpect(jsonPath("$[*].type").value(containsInAnyOrder(
                "ORDER_CREATED", "ORDER_PREPARING", "VISIT_CLOSED"
            )))
            .andExpect(jsonPath("$[*].visitId").value(everyItem(`is`(5))))
        notificationsAs(9).andExpect(jsonPath("$[0].entityId").value(22)).andExpect(jsonPath("$.length()").value(1))
        notificationsAs(11).andExpect(jsonPath("$.length()").value(4))
        notificationsAs(12).andExpect(jsonPath("$.length()").value(2))
            .andExpect(jsonPath("$[*].type").value(everyItem(`is`("ORDER_CREATED"))))
        notificationsAs(13).andExpect(jsonPath("$.length()").value(0))
    }

    @Test
    fun `requires a valid token to read notifications`() {
        mvc.perform(get("/api/v1/notifications")).andExpect(status().isUnauthorized)
        mvc.perform(get("/api/v1/notifications").header(HttpHeaders.AUTHORIZATION, "Bearer invalid"))
            .andExpect(status().isUnauthorized)
    }

    private fun send(topic: String, key: String, payload: String) {
        producer.send(topic, key, payload).get(10, TimeUnit.SECONDS)
    }

    private fun notificationsAs(id: Int) = mvc.perform(
        get("/api/v1/notifications").header(HttpHeaders.AUTHORIZATION, "Bearer ${token(id)}")
    ).andExpect(status().isOk)

    private fun token(id: Int): String {
        val now = Instant.now()
        val claims = JwtClaimsSet.builder().issuer(JWT_ISSUER).subject(id.toString())
            .issuedAt(now).expiresAt(now.plusSeconds(60)).build()
        return JwtKeys(TEST_SECRET).encoder()
            .encode(JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(), claims)).tokenValue
    }

    @TestConfiguration(proxyBeanMethods = false)
    class Containers {
        @Bean
        @ServiceConnection
        fun kafka(): KafkaContainer = KafkaContainer("apache/kafka:4.4.0")
            .withStartupTimeout(Duration.ofMinutes(2))

        @Bean
        @ServiceConnection
        fun postgres() = PostgreSQLContainer("postgres:17-alpine")
    }
}
