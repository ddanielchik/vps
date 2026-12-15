package ru.severnoyesiyanieback.user.adapter.service

import org.springframework.beans.factory.annotation.Value
import org.springframework.dao.DuplicateKeyException
import org.springframework.http.HttpStatus
import org.springframework.security.crypto.password.PasswordEncoder
import org.springframework.stereotype.Service
import org.springframework.transaction.ReactiveTransactionManager
import org.springframework.transaction.reactive.TransactionalOperator
import org.springframework.web.server.ResponseStatusException
import reactor.core.publisher.Flux
import reactor.core.publisher.Mono
import reactor.core.scheduler.Schedulers
import ru.severnoyesiyanieback.user.application.UserAccounts
import ru.severnoyesiyanieback.user.domain.AccountActionRejected
import ru.severnoyesiyanieback.user.domain.User
import ru.severnoyesiyanieback.user.domain.UserRole
import ru.severnoyesiyanieback.user.adapter.http.dto.CreateUserRequest
import ru.severnoyesiyanieback.user.adapter.http.dto.UpdateUserRequest
import ru.severnoyesiyanieback.user.adapter.http.dto.UserResponse
import ru.severnoyesiyanieback.user.domain.exception.UserAlreadyExistsException
import ru.severnoyesiyanieback.user.adapter.persistence.R2dbcAccountStore
import ru.severnoyesiyanieback.user.adapter.persistence.UserRepository

@Service
class UserService(
    userRepository: UserRepository,
    transactionManager: ReactiveTransactionManager,
    passwordEncoder: PasswordEncoder,
    @Value("\${app.lord.email:}") bootstrapLordEmail: String = ""
) {
    private val transactions = TransactionalOperator.create(transactionManager)
    private val accounts = UserAccounts(
        R2dbcAccountStore(userRepository),
        { password -> Mono.fromCallable { passwordEncoder.encode(password) }.subscribeOn(Schedulers.boundedElastic()) },
        bootstrapLordEmail
    )

    fun createUser(request: CreateUserRequest): Mono<UserResponse> =
        accounts.create(request.name, request.email, request.role, request.password)
            .map(::toResponse)
            .onErrorMap(DuplicateKeyException::class.java) { UserAlreadyExistsException(request.email) }

    fun getAllUsers(): Flux<UserResponse> = accounts.all().map(::toResponse)

    fun getUserById(userId: Int): Mono<UserResponse> = accounts.find(userId).map(::toResponse)

    fun updateUser(userId: Int, request: UpdateUserRequest): Mono<UserResponse> =
        transactions.transactional(accounts.update(userId, request.name, request.email, request.status).map(::toResponse))
            .onErrorMap(DuplicateKeyException::class.java) { UserAlreadyExistsException(request.email) }

    fun changeRole(actorId: Int, userId: Int, role: UserRole): Mono<UserResponse> =
        transactions.transactional(accounts.changeRole(actorId, userId, role).map(::toResponse))
            .onErrorMap(AccountActionRejected::class.java) { failure ->
                ResponseStatusException(if (failure.conflict) HttpStatus.CONFLICT else HttpStatus.FORBIDDEN, failure.message)
            }

    fun deleteUser(userId: Int): Mono<Void> = transactions.transactional(accounts.block(userId)).then()

    private fun toResponse(account: User) = UserResponse.Builder()
        .idUser(requireNotNull(account.idUser))
        .name(account.name)
        .email(account.email)
        .role(account.role)
        .status(account.status)
        .build()
}
