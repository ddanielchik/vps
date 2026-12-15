package ru.severnoyesiyanieBack.adapter.service

import org.springframework.data.domain.Page
import org.springframework.data.domain.PageRequest
import org.springframework.data.domain.Sort
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import ru.severnoyesiyanieBack.application.port.VisitMenu
import ru.severnoyesiyanieBack.application.port.VisitOrderEvents
import ru.severnoyesiyanieBack.application.VisitWorkflow
import ru.severnoyesiyanieBack.adapter.client.MenuClient
import ru.severnoyesiyanieBack.adapter.client.UserClient
import ru.severnoyesiyanieBack.adapter.client.awaitResponse
import ru.severnoyesiyanieBack.domain.VisitRules
import ru.severnoyesiyanieBack.domain.VisitTaste
import ru.severnoyesiyanieBack.adapter.http.dto.CreateVisitRequest
import ru.severnoyesiyanieBack.adapter.http.dto.MenuItemResponse
import ru.severnoyesiyanieBack.adapter.http.dto.UpdateVisitRequest
import ru.severnoyesiyanieBack.adapter.http.dto.VisitPreferencesRequest
import ru.severnoyesiyanieBack.adapter.http.dto.VisitResponse
import ru.severnoyesiyanieBack.adapter.persistence.entity.Visit
import ru.severnoyesiyanieBack.adapter.persistence.VisitRepository

@Service
class VisitService(
    private val visitRepository: VisitRepository,
    userClient: UserClient,
    menuClient: MenuClient,
    visitOrderEvents: VisitOrderEvents = VisitOrderEvents { }
) {
    private val workflow = VisitWorkflow(
        JpaVisitStore(visitRepository),
        { userId -> userClient.getUser(userId).awaitResponse().actor() },
        object : VisitMenu<MenuItemResponse> {
            override fun tags(ids: Set<Int>): List<VisitTaste> =
                menuClient.getTags(ids).awaitResponse().map { VisitTaste(it.idTag, it.name) }

            override fun recommendations(tastes: Set<String>): List<MenuItemResponse> =
                menuClient.getRecommendations(tastes).awaitResponse()
        },
        visitOrderEvents
    )

    @Transactional(readOnly = true)
    fun getVisitById(id: Int, clientId: Int? = null): VisitResponse =
        visitAction { toResponse(workflow.find(id, clientId)) }

    @Transactional
    fun openVisit(request: CreateVisitRequest): VisitResponse =
        visitAction { toResponse(workflow.open(request.clientId, request.tableNumber)) }

    @Transactional
    fun updateVisit(id: Int, request: UpdateVisitRequest): VisitResponse =
        visitAction { toResponse(workflow.changeTable(id, request.tableNumber)) }

    @Transactional(readOnly = true)
    fun getAllVisits(page: Int, size: Int, clientId: Int? = null): Page<VisitResponse> = visitAction {
        VisitRules.requireValidPage(page)
        val pageable = PageRequest.of(page, size.coerceIn(1, 50), Sort.by("idVisit"))
        val visits = if (clientId == null) visitRepository.findAll(pageable)
            else visitRepository.findByClientId(clientId, pageable)
        visits.map(::toResponse)
    }

    @Transactional
    fun closeVisit(id: Int): VisitResponse = visitAction { toResponse(workflow.close(id)) }

    @Transactional
    fun updateTastePreferences(id: Int, request: VisitPreferencesRequest, clientId: Int? = null): VisitResponse =
        visitAction { toResponse(workflow.changeTastes(id, request.tasteTagIds, clientId)) }

    @Transactional(readOnly = true)
    fun getRecommendations(visitId: Int, clientId: Int? = null): List<MenuItemResponse> =
        visitAction { workflow.recommendations(visitId, clientId) }

    private fun toResponse(visit: Visit): VisitResponse = VisitResponse.Builder()
        .idVisit(requireNotNull(visit.idVisit))
        .clientId(visit.clientId)
        .tableNumber(visit.tableNumber)
        .openedAt(visit.openedAt)
        .closedAt(visit.closedAt)
        .status(visit.status)
        .tastePreferences(visit.tastePreferences.map { it.name })
        .build()
}
