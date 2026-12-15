package ru.severnoyesiyanieback.user.adapter.http.dto

import jakarta.validation.constraints.Email
import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.Size

import ru.severnoyesiyanieback.user.domain.UserStatus

data class UpdateUserRequest(
    @field:NotBlank @field:Size(max = 50)
    val name: String,
    @field:NotBlank @field:Email @field:Size(max = 100)
    val email: String,
    val status: UserStatus? = null
)
