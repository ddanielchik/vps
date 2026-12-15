package ru.severnoyesiyanieBack.adapter.http

import io.swagger.v3.oas.annotations.security.SecurityRequirement
import jakarta.validation.Valid
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.security.core.annotation.AuthenticationPrincipal
import org.springframework.security.oauth2.jwt.Jwt
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.PutMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.ResponseStatus
import org.springframework.web.bind.annotation.RestController
import ru.severnoyesiyanieBack.adapter.client.UserClient
import ru.severnoyesiyanieBack.adapter.client.getActiveUser
import ru.severnoyesiyanieBack.adapter.http.dto.CreateVisitRequest
import ru.severnoyesiyanieBack.adapter.http.dto.MenuItemResponse
import ru.severnoyesiyanieBack.adapter.http.dto.UpdateVisitRequest
import ru.severnoyesiyanieBack.adapter.http.dto.VisitPreferencesRequest
import ru.severnoyesiyanieBack.adapter.http.dto.VisitResponse
import ru.severnoyesiyanieBack.domain.VisitRules
import ru.severnoyesiyanieBack.config.currentUserId
import ru.severnoyesiyanieBack.adapter.service.VisitService
import ru.severnoyesiyanieBack.adapter.service.actor
import ru.severnoyesiyanieBack.adapter.service.visitAction

@RestController
@RequestMapping("/api/v1/visits")
@SecurityRequirement(name = "bearerAuth")
class VisitController(private val visitService: VisitService, private val users: UserClient) {
    @GetMapping("/{id}")
    fun getVisitById(@PathVariable id: Int, @AuthenticationPrincipal jwt: Jwt): VisitResponse =
        visitService.getVisitById(id, clientFilter(jwt))

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    fun openVisit(
        @Valid @RequestBody request: CreateVisitRequest,
        @AuthenticationPrincipal jwt: Jwt
    ): VisitResponse {
        val currentUser = users.getActiveUser(jwt.currentUserId())
        visitAction { VisitRules.requireOpenPermission(currentUser.actor(), request.clientId) }
        return visitService.openVisit(request)
    }

    @GetMapping
    fun getAllVisits(
        @RequestParam(defaultValue = "0") page: Int,
        @RequestParam(defaultValue = "10") size: Int,
        @AuthenticationPrincipal jwt: Jwt
    ): ResponseEntity<List<VisitResponse>> {
        val visits = visitService.getAllVisits(page, size, clientFilter(jwt))
        return ResponseEntity.ok().header("X-Total-Count", visits.totalElements.toString()).body(visits.content)
    }

    @PutMapping("/{id}")
    fun updateTableNumber(
        @PathVariable id: Int,
        @Valid @RequestBody request: UpdateVisitRequest,
        @AuthenticationPrincipal jwt: Jwt
    ): VisitResponse {
        requireWaiter(jwt)
        return visitService.updateVisit(id, request)
    }

    @PutMapping("/{id}/preferences")
    fun updateTastePreferences(
        @PathVariable id: Int,
        @Valid @RequestBody request: VisitPreferencesRequest,
        @AuthenticationPrincipal jwt: Jwt
    ): VisitResponse {
        val currentUser = users.getActiveUser(jwt.currentUserId())
        val actor = currentUser.actor()
        visitAction { VisitRules.requirePreferencesPermission(actor) }
        val clientId = VisitRules.ownVisitsOnly(actor)
        return visitService.updateTastePreferences(id, request, clientId)
    }

    @PostMapping("/{id}/close")
    fun closeVisit(@PathVariable id: Int, @AuthenticationPrincipal jwt: Jwt): VisitResponse {
        requireWaiter(jwt)
        return visitService.closeVisit(id)
    }

    @GetMapping("/{id}/recommendations")
    fun getRecommendations(@PathVariable id: Int, @AuthenticationPrincipal jwt: Jwt): List<MenuItemResponse> =
        visitService.getRecommendations(id, clientFilter(jwt))

    private fun clientFilter(jwt: Jwt): Int? {
        val currentUser = users.getActiveUser(jwt.currentUserId())
        return VisitRules.ownVisitsOnly(currentUser.actor())
    }

    private fun requireWaiter(jwt: Jwt) {
        val currentUser = users.getActiveUser(jwt.currentUserId())
        visitAction { VisitRules.requireWaiter(currentUser.actor()) }
    }
}
