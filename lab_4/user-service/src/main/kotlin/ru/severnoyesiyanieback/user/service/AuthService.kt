package ru.severnoyesiyanieback.user.service

import org.springframework.http.HttpStatus
import org.springframework.security.crypto.password.PasswordEncoder
import org.springframework.security.oauth2.jose.jws.MacAlgorithm
import org.springframework.security.oauth2.jwt.JwsHeader
import org.springframework.security.oauth2.jwt.JwtClaimsSet
import org.springframework.security.oauth2.jwt.JwtEncoder
import org.springframework.security.oauth2.jwt.JwtEncoderParameters
import org.springframework.stereotype.Service
import org.springframework.web.server.ResponseStatusException
import reactor.core.publisher.Mono
import reactor.core.scheduler.Schedulers
import ru.severnoyesiyanieback.user.dto.LoginRequest
import ru.severnoyesiyanieback.user.dto.LoginResponse
import ru.severnoyesiyanieback.user.application.AuthenticateAccount
import ru.severnoyesiyanieback.user.domain.Account
import ru.severnoyesiyanieback.user.domain.InvalidCredentials
import ru.severnoyesiyanieback.user.repository.toAccount
import ru.severnoyesiyanieback.user.repository.UserRepository
import ru.severnoyesiyanieback.security.JWT_ISSUER
import java.time.Duration
import java.time.Instant
import java.util.UUID

@Service
class AuthService(
    users: UserRepository,
    passwordEncoder: PasswordEncoder,
    private val jwtEncoder: JwtEncoder
) {
    private val authenticate = AuthenticateAccount(
        { email -> users.findByEmail(email).map { it.toAccount() } },
        { password, hash ->
            Mono.fromCallable { passwordEncoder.matches(password, hash) }.subscribeOn(Schedulers.boundedElastic())
        },
        requireNotNull(passwordEncoder.encode(UUID.randomUUID().toString()))
    )

    fun login(request: LoginRequest): Mono<LoginResponse> = authenticate.authenticate(request.email, request.password)
        .map(::issueToken)
        .onErrorMap(InvalidCredentials::class.java) { ResponseStatusException(HttpStatus.UNAUTHORIZED, it.message) }

    private fun issueToken(user: Account): LoginResponse {
        val now = Instant.now()
        val claims = JwtClaimsSet.builder()
            .issuer(JWT_ISSUER)
            .subject(requireNotNull(user.id).toString())
            .issuedAt(now)
            .expiresAt(now.plus(Duration.ofMinutes(30)))
            .claim("role", user.role.name)
            .build()
        val header = JwsHeader.with(MacAlgorithm.HS256).build()
        return LoginResponse(jwtEncoder.encode(JwtEncoderParameters.from(header, claims)).tokenValue)
    }
}
