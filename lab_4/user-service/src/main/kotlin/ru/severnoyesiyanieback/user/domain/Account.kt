package ru.severnoyesiyanieback.user.domain

import ru.severnoyesiyanieback.user.entity.UserRole
import ru.severnoyesiyanieback.user.entity.UserStatus

data class Account(
    val id: Int? = null,
    val name: String,
    val email: String,
    val role: UserRole,
    val status: UserStatus = UserStatus.ACTIVE,
    val passwordHash: String? = null
)

object AccountAccessPolicy {
    fun isActive(status: UserStatus): Boolean = status == UserStatus.ACTIVE

    fun canManage(role: UserRole, status: UserStatus): Boolean =
        isActive(status) && role == UserRole.LORD

    fun canAccessProfile(role: UserRole, status: UserStatus, readingOwnProfile: Boolean): Boolean =
        isActive(status) && (canManage(role, status) || readingOwnProfile)
}

class AccountActionRejected(val conflict: Boolean, message: String) : RuntimeException(message)
class InvalidCredentials : RuntimeException("Invalid email or password")
