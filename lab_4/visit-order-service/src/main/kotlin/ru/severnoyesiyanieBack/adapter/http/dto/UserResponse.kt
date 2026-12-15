package ru.severnoyesiyanieBack.adapter.http.dto

import ru.severnoyesiyanieBack.domain.UserRole
import ru.severnoyesiyanieBack.domain.UserStatus

data class UserResponse(
    val idUser: Int,
    val role: UserRole,
    val status: UserStatus = UserStatus.ACTIVE
)