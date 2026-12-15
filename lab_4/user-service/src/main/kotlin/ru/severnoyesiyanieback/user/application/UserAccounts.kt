package ru.severnoyesiyanieback.user.application

import kotlin.jvm.optionals.getOrNull
import reactor.core.publisher.Flux
import reactor.core.publisher.Mono
import ru.severnoyesiyanieback.user.application.port.AccountStore
import ru.severnoyesiyanieback.user.domain.AccountAccessPolicy
import ru.severnoyesiyanieback.user.domain.AccountActionRejected
import ru.severnoyesiyanieback.user.domain.InvalidCredentials
import ru.severnoyesiyanieback.user.domain.User
import ru.severnoyesiyanieback.user.domain.UserRole
import ru.severnoyesiyanieback.user.domain.UserStatus
import ru.severnoyesiyanieback.user.domain.exception.UserNotFoundException

class UserAccounts(
    private val accounts: AccountStore,
    private val encodePassword: (String) -> Mono<String>,
    private val bootstrapLordEmail: String
) {
    fun create(name: String, email: String, role: UserRole, password: String): Mono<User> =
        encodePassword(password).flatMap { hash -> accounts.save(User(name = name, email = email, role = role, passwordHash = hash)) }

    fun all(): Flux<User> = Flux.defer(accounts::all)

    fun find(id: Int): Mono<User> =
        Mono.defer { accounts.find(id) }.switchIfEmpty(Mono.error(UserNotFoundException(id)))

    fun update(id: Int, name: String, email: String, status: UserStatus?): Mono<User> =
        findForUpdate(id).flatMap { account ->
            accounts.save(account.copy(name = name, email = email, status = status ?: account.status))
        }

    fun changeRole(actorId: Int, id: Int, role: UserRole): Mono<User> {
        if (actorId == id) return Mono.error(AccountActionRejected(false, "You cannot change your own role"))
        return accounts.findForRoleChange(actorId, id).collectList().flatMap { rows ->
            val actor = rows.find { it.idUser == actorId }
            if (actor == null || !AccountAccessPolicy.canManage(actor.role, actor.status)) {
                return@flatMap Mono.error(AccountActionRejected(false, "Only an active LORD can change roles"))
            }

            val account = rows.find { it.idUser == id } ?: return@flatMap Mono.error(UserNotFoundException(id))
            when {
                account.role == role -> Mono.just(account)
                account.email == bootstrapLordEmail && role != UserRole.LORD -> Mono.error(AccountActionRejected(true, "The bootstrap LORD role cannot be changed"))
                else -> accounts.save(account.copy(role = role))
            }
        }
    }

    fun block(id: Int): Mono<User> = findForUpdate(id)
        .filter { AccountAccessPolicy.isActive(it.status) }
        .flatMap { accounts.save(it.copy(status = UserStatus.BLOCKED)) }

    private fun findForUpdate(id: Int): Mono<User> =
        Mono.defer { accounts.findForUpdate(id) }.switchIfEmpty(Mono.error(UserNotFoundException(id)))
}

class AuthenticateAccount(
    private val findByEmail: (String) -> Mono<User>,
    private val passwordMatches: (String, String) -> Mono<Boolean>,
    private val dummyHash: String
) {
    fun authenticate(email: String, password: String): Mono<User> = findByEmail(email).singleOptional().flatMap { result ->
        val account = result.getOrNull()
        val hash = account?.passwordHash
        passwordMatches(password, hash ?: dummyHash).flatMap { matches ->
            if (account == null || hash == null || !matches || !AccountAccessPolicy.isActive(account.status)) {
                Mono.error(InvalidCredentials())
            } else {
                Mono.just(account)
            }
        }
    }
}
