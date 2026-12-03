package ru.severnoyesiyanieback.files.adapter

import jakarta.servlet.DispatcherType
import org.springframework.beans.factory.annotation.Value
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.http.HttpMethod
import org.springframework.security.config.annotation.web.builders.HttpSecurity
import org.springframework.security.config.http.SessionCreationPolicy
import org.springframework.security.oauth2.jwt.JwtDecoder
import org.springframework.security.web.SecurityFilterChain
import ru.severnoyesiyanieback.security.JwtKeys

@Configuration(proxyBeanMethods = false)
class FileSecurityConfig(@Value("\${app.jwt.secret}") secret: String) {
    private val keys = JwtKeys(secret)

    @Bean
    fun jwtDecoder(): JwtDecoder = keys.decoder()

    @Bean
    fun security(http: HttpSecurity): SecurityFilterChain = http
        .csrf { it.disable() }
        .sessionManagement { it.sessionCreationPolicy(SessionCreationPolicy.STATELESS) }
        .authorizeHttpRequests { requests ->
            requests.dispatcherTypeMatchers(DispatcherType.ERROR).permitAll()
                .requestMatchers(HttpMethod.GET, "/v3/api-docs/**", "/actuator/health", "/api/v1/files/*", "/internal/v1/files/*")
                .permitAll()
                .requestMatchers(HttpMethod.POST, "/api/v1/files").authenticated()
                .anyRequest().denyAll()
        }
        .oauth2ResourceServer { it.jwt {} }
        .build()
}
