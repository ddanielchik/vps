package ru.severnoyesiyanieback.user.domain

object AccountAccessPolicy {
    fun isActive(status: UserStatus): Boolean = status == UserStatus.ACTIVE

    fun canManage(role: UserRole, status: UserStatus): Boolean =
        isActive(status) && role == UserRole.LORD

    fun canAccessProfile(role: UserRole, status: UserStatus, readingOwnProfile: Boolean): Boolean =
        isActive(status) && (canManage(role, status) || readingOwnProfile)
}

class AccountActionRejected(val conflict: Boolean, message: String) : RuntimeException(message)
class InvalidCredentials : RuntimeException("Invalid email or password")
