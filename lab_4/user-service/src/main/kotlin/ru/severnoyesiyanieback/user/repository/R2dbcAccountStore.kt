package ru.severnoyesiyanieback.user.repository

import ru.severnoyesiyanieback.user.application.AccountStore
import ru.severnoyesiyanieback.user.domain.Account
import ru.severnoyesiyanieback.user.entity.User

internal class R2dbcAccountStore(private val repository: UserRepository) : AccountStore {
    override fun find(id: Int) = repository.findById(id).map(User::toAccount)

    override fun findForUpdate(id: Int) = repository.findByIdForUpdate(id).map(User::toAccount)

    override fun findForRoleChange(actorId: Int, id: Int) =
        repository.findForRoleChange(actorId, id).map(User::toAccount)

    override fun all() = repository.findAll().map(User::toAccount)

    override fun save(account: Account) =
        repository.save(User(account.id, account.name, account.email, account.role, account.status, account.passwordHash))
            .map(User::toAccount)
}

internal fun User.toAccount() = Account(idUser, name, email, role, status, passwordHash)
