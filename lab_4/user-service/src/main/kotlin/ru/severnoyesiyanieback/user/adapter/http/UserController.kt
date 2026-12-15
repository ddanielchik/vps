package ru.severnoyesiyanieback.user.adapter.http

import io.swagger.v3.oas.annotations.security.SecurityRequirement
import jakarta.validation.Valid
import org.springframework.http.HttpStatus
import org.springframework.security.core.annotation.AuthenticationPrincipal
import org.springframework.security.oauth2.jwt.Jwt
import org.springframework.web.bind.annotation.DeleteMapping
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PatchMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.PutMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.ResponseStatus
import org.springframework.web.bind.annotation.RestController
import org.springframework.web.server.ResponseStatusException
import reactor.core.publisher.Flux
import reactor.core.publisher.Mono
import ru.severnoyesiyanieback.user.adapter.http.dto.ChangeUserRoleRequest
import ru.severnoyesiyanieback.user.adapter.http.dto.CreateUserRequest
import ru.severnoyesiyanieback.user.adapter.http.dto.UpdateUserRequest
import ru.severnoyesiyanieback.user.adapter.http.dto.UserResponse
import ru.severnoyesiyanieback.user.adapter.service.UserService

@RestController
@RequestMapping("/api/v1/users")
@SecurityRequirement(name = "bearerAuth")
class UserController(private val userService: UserService) {
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    fun createUser(@Valid @RequestBody request: CreateUserRequest): Mono<UserResponse> =
        userService.createUser(request)

    @GetMapping
    fun getAllUsers(): Flux<UserResponse> = userService.getAllUsers()

    @GetMapping("/{userId}")
    fun getUserById(@PathVariable userId: Int): Mono<UserResponse> = userService.getUserById(userId)

    @PutMapping("/{userId}")
    fun updateUser(@PathVariable userId: Int, @Valid @RequestBody request: UpdateUserRequest): Mono<UserResponse> =
        userService.updateUser(userId, request)

    @PatchMapping("/{userId}/role")
    fun changeRole(
        @AuthenticationPrincipal jwt: Jwt,
        @PathVariable userId: Int,
        @RequestBody request: ChangeUserRoleRequest,
    ): Mono<UserResponse> {
        val actorId = jwt.subject?.toIntOrNull()
            ?: throw ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid token subject")
        return userService.changeRole(actorId, userId, request.role)
    }

    @DeleteMapping("/{userId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    fun deleteUser(@PathVariable userId: Int): Mono<Void> = userService.deleteUser(userId)
}
