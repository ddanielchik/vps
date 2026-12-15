package ru.severnoyesiyanieback.user.adapter.persistence

import org.springframework.data.r2dbc.repository.Query
import org.springframework.data.repository.query.Param
import org.springframework.data.repository.reactive.ReactiveCrudRepository
import reactor.core.publisher.Flux
import reactor.core.publisher.Mono
import ru.severnoyesiyanieback.user.domain.User

interface UserRepository : ReactiveCrudRepository<User, Int> {
    fun findByEmail(email: String): Mono<User>

    @Query("SELECT * FROM users WHERE id_user = :userId FOR UPDATE")
    fun findByIdForUpdate(@Param("userId") userId: Int): Mono<User>

    @Query("SELECT * FROM users WHERE id_user IN (:actorId, :userId) ORDER BY id_user FOR UPDATE")
    fun findForRoleChange(@Param("actorId") actorId: Int, @Param("userId") userId: Int): Flux<User>
}
