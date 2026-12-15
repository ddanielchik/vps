package ru.severnoyesiyanieback.user.application.port

import reactor.core.publisher.Flux
import reactor.core.publisher.Mono
import ru.severnoyesiyanieback.user.domain.User

interface AccountStore {
    fun find(id: Int): Mono<User>
    fun findForUpdate(id: Int): Mono<User>
    fun findForRoleChange(actorId: Int, id: Int): Flux<User>
    fun all(): Flux<User>
    fun save(account: User): Mono<User>
}
