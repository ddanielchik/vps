package ru.severnoyesiyanieback.user.service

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
import ru.severnoyesiyanieback.user.dto.CreateUserRequest
import ru.severnoyesiyanieback.user.dto.UpdateUserRequest
import ru.severnoyesiyanieback.user.dto.UserResponse
import ru.severnoyesiyanieback.user.entity.User
import ru.severnoyesiyanieback.user.entity.UserRole
import ru.severnoyesiyanieback.user.entity.UserStatus
import ru.severnoyesiyanieback.user.exception.UserAlreadyExistsException
import ru.severnoyesiyanieback.user.exception.UserNotFoundException
import ru.severnoyesiyanieback.user.repository.UserRepository

@Service
class UserService(
    private val userRepository: UserRepository,
    transactionManager: ReactiveTransactionManager,
    private val passwordEncoder: PasswordEncoder,
    @param:Value("\${app.lord.email:}") private val bootstrapLordEmail: String = "",
) {
    private val transactions = TransactionalOperator.create(transactionManager)

    fun createUser(request: CreateUserRequest): Mono<UserResponse> =
        Mono.fromCallable { passwordEncoder.encode(request.password) }
            .subscribeOn(Schedulers.boundedElastic())
            .flatMap { passwordHash ->
                userRepository.save(User(
                    name = request.name,
                    email = request.email,
                    role = request.role,
                    passwordHash = passwordHash
                ))
            }
            .map(::toResponse)
            .onErrorMap(DuplicateKeyException::class.java) { UserAlreadyExistsException(request.email) }

    fun getAllUsers(): Flux<UserResponse> = Flux.defer { userRepository.findAll() }.map(::toResponse)

    fun getUserById(userId: Int): Mono<UserResponse> = findUser(userId).map(::toResponse)

    fun updateUser(userId: Int, request: UpdateUserRequest): Mono<UserResponse> =
        transactions.transactional(
            findUserForUpdate(userId).flatMap { user ->
                userRepository.save(user.copy(name = request.name, email = request.email, status = request.status ?: user.status))
            }.map(::toResponse)
        ).onErrorMap(DuplicateKeyException::class.java) { UserAlreadyExistsException(request.email) }

    fun changeRole(actorId: Int, userId: Int, role: UserRole): Mono<UserResponse> {
        if (actorId == userId) {
            return Mono.error(ResponseStatusException(HttpStatus.FORBIDDEN, "You cannot change your own role"))
        }

        return transactions.transactional(
            userRepository.findForRoleChange(actorId, userId).collectList().flatMap { accounts ->
                val actor = accounts.find { it.idUser == actorId }
                if (actor == null || actor.role != UserRole.LORD || actor.status != UserStatus.ACTIVE) {
                    return@flatMap Mono.error(ResponseStatusException(HttpStatus.FORBIDDEN, "Only an active LORD can change roles"))
                }

                val user = accounts.find { it.idUser == userId }
                    ?: return@flatMap Mono.error(UserNotFoundException(userId))
                when {
                    user.role == role -> Mono.just(user)
                    user.email == bootstrapLordEmail && role != UserRole.LORD ->
                        Mono.error(ResponseStatusException(HttpStatus.CONFLICT, "The bootstrap LORD role cannot be changed"))
                    else -> userRepository.save(user.copy(role = role))
                }
            }.map(::toResponse)
        )
    }

    fun deleteUser(userId: Int): Mono<Void> = transactions.transactional(
        findUserForUpdate(userId)
            .filter { it.status != UserStatus.BLOCKED }
            .flatMap { user -> userRepository.save(user.copy(status = UserStatus.BLOCKED)) }
    ).then()

    private fun findUserForUpdate(userId: Int): Mono<User> = Mono.defer { userRepository.findByIdForUpdate(userId) }
        .switchIfEmpty(Mono.error(UserNotFoundException(userId)))

    private fun findUser(userId: Int): Mono<User> = Mono.defer { userRepository.findById(userId) }
        .switchIfEmpty(Mono.error(UserNotFoundException(userId)))

    private fun toResponse(user: User) = UserResponse.Builder()
        .idUser(requireNotNull(user.idUser))
        .name(user.name)
        .email(user.email)
        .role(user.role)
        .status(user.status)
        .build()
}
