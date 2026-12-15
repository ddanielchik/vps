package ru.severnoyesiyanieback.user.domain

data class User(
    val idUser: Int? = null,
    val name: String,
    val email: String,
    val role: UserRole = UserRole.CLIENT,
    val status: UserStatus = UserStatus.ACTIVE,
    val passwordHash: String? = null
)
