package ru.severnoyesiyanieback.user.application

import reactor.core.publisher.Flux
import reactor.core.publisher.Mono
import ru.severnoyesiyanieback.user.domain.Account
import ru.severnoyesiyanieback.user.domain.AccountAccessPolicy
import ru.severnoyesiyanieback.user.domain.AccountActionRejected
import ru.severnoyesiyanieback.user.domain.InvalidCredentials
import ru.severnoyesiyanieback.user.entity.UserRole
import ru.severnoyesiyanieback.user.entity.UserStatus
import ru.severnoyesiyanieback.user.exception.UserNotFoundException

interface AccountStore {
    fun find(id: Int): Mono<Account>
    fun findForUpdate(id: Int): Mono<Account>
    fun findForRoleChange(actorId: Int, id: Int): Flux<Account>
    fun all(): Flux<Account>
    fun save(account: Account): Mono<Account>
}

class UserAccounts(
    private val accounts: AccountStore,
    private val encodePassword: (String) -> Mono<String>,
    private val bootstrapLordEmail: String
) {
    fun create(name: String, email: String, role: UserRole, password: String): Mono<Account> =
        encodePassword(password).flatMap { hash -> accounts.save(Account(name = name, email = email, role = role, passwordHash = hash)) }

    fun all(): Flux<Account> = Flux.defer(accounts::all)

    fun find(id: Int): Mono<Account> =
        Mono.defer { accounts.find(id) }.switchIfEmpty(Mono.error(UserNotFoundException(id)))

    fun update(id: Int, name: String, email: String, status: UserStatus?): Mono<Account> =
        findForUpdate(id).flatMap { account ->
            accounts.save(account.copy(name = name, email = email, status = status ?: account.status))
        }

    fun changeRole(actorId: Int, id: Int, role: UserRole): Mono<Account> {
        if (actorId == id) return Mono.error(AccountActionRejected(false, "You cannot change your own role"))
        return accounts.findForRoleChange(actorId, id).collectList().flatMap { rows ->
            val actor = rows.find { it.id == actorId }
            if (actor == null || !AccountAccessPolicy.canManage(actor.role, actor.status)) {
                return@flatMap Mono.error(AccountActionRejected(false, "Only an active LORD can change roles"))
            }

            val account = rows.find { it.id == id } ?: return@flatMap Mono.error(UserNotFoundException(id))
            when {
                account.role == role -> Mono.just(account)
                account.email == bootstrapLordEmail && role != UserRole.LORD -> Mono.error(AccountActionRejected(true, "The bootstrap LORD role cannot be changed"))
                else -> accounts.save(account.copy(role = role))
            }
        }
    }

    fun block(id: Int): Mono<Account> = findForUpdate(id)
        .filter { AccountAccessPolicy.isActive(it.status) }
        .flatMap { accounts.save(it.copy(status = UserStatus.BLOCKED)) }

    private fun findForUpdate(id: Int): Mono<Account> =
        Mono.defer { accounts.findForUpdate(id) }.switchIfEmpty(Mono.error(UserNotFoundException(id)))
}

class AuthenticateAccount(
    private val findByEmail: (String) -> Mono<Account>,
    private val passwordMatches: (String, String) -> Mono<Boolean>,
    private val dummyHash: String
) {
    fun authenticate(email: String, password: String): Mono<Account> = findByEmail(email).singleOptional().flatMap { result ->
        val account = result.orElse(null)
        val hash = account?.passwordHash
        passwordMatches(password, hash ?: dummyHash).map { matches ->
            if (account == null || hash == null || !matches || !AccountAccessPolicy.isActive(account.status)) {
                throw InvalidCredentials()
            }
            account
        }
    }
}
