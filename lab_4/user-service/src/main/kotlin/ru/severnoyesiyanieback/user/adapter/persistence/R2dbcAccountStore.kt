package ru.severnoyesiyanieback.user.adapter.persistence

import ru.severnoyesiyanieback.user.application.port.AccountStore
import ru.severnoyesiyanieback.user.domain.User

internal class R2dbcAccountStore(private val repository: UserRepository) : AccountStore {
    override fun find(id: Int) = repository.findById(id)

    override fun findForUpdate(id: Int) = repository.findByIdForUpdate(id)

    override fun findForRoleChange(actorId: Int, id: Int) = repository.findForRoleChange(actorId, id)

    override fun all() = repository.findAll()

    override fun save(account: User) = repository.save(account)
}
