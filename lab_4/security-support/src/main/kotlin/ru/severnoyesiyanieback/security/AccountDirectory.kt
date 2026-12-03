package ru.severnoyesiyanieback.security

import java.net.http.HttpClient
import java.time.Duration
import org.springframework.cloud.client.loadbalancer.LoadBalanced
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.context.annotation.Primary
import org.springframework.http.HttpStatus
import org.springframework.http.client.JdkClientHttpRequestFactory
import org.springframework.security.oauth2.jwt.Jwt
import org.springframework.web.client.RestClient
import org.springframework.web.client.RestClientException
import org.springframework.web.client.RestClientResponseException
import org.springframework.web.server.ResponseStatusException

data class AccountAccess(val idUser: Int, val role: String, val status: String)

class AccountDirectory(private val client: RestClient) {
    fun activeAccount(jwt: Jwt): AccountAccess {
        val userId = jwt.subject?.toIntOrNull()?.takeIf { it > 0 }
            ?: throw ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid token subject")
        val account = try {
            client.get().uri("http://user-service/internal/v1/users/{id}", userId)
                .retrieve().body(AccountAccess::class.java)
        } catch (exception: RestClientResponseException) {
            if (exception.statusCode == HttpStatus.NOT_FOUND) {
                throw ResponseStatusException(HttpStatus.FORBIDDEN, "Account is unavailable")
            }
            throw ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Could not check the account", exception)
        } catch (exception: RestClientException) {
            throw ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Could not check the account", exception)
        }
        if (account == null || account.idUser != userId || account.status != "ACTIVE") {
            throw ResponseStatusException(HttpStatus.FORBIDDEN, "Account is unavailable")
        }
        return account
    }
}

@Configuration(proxyBeanMethods = false)
class AccountDirectoryConfiguration {
    @Bean
    @Primary
    fun restClientBuilder(): RestClient.Builder = RestClient.builder()

    @Bean
    @LoadBalanced
    fun serviceRestClientBuilder(): RestClient.Builder {
        val client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(2)).build()
        val factory = JdkClientHttpRequestFactory(client).apply { setReadTimeout(Duration.ofSeconds(3)) }
        return RestClient.builder().requestFactory(factory)
    }

    @Bean
    fun accountDirectory(@LoadBalanced builder: RestClient.Builder): AccountDirectory = AccountDirectory(builder.build())
}
