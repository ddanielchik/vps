package ru.severnoyesiyanieBack.application

import java.time.LocalDateTime
import ru.severnoyesiyanieBack.domain.VisitActor
import ru.severnoyesiyanieBack.domain.VisitRules
import ru.severnoyesiyanieBack.domain.VisitState
import ru.severnoyesiyanieBack.domain.VisitTaste
import ru.severnoyesiyanieBack.entity.VisitStatus
import ru.severnoyesiyanieBack.exception.TasteTagsNotFoundException
import ru.severnoyesiyanieBack.exception.VisitNotFoundException

interface VisitStore<Visit : VisitState> {
    fun find(id: Int): Visit?
    fun newVisit(clientId: Int, tableNumber: Int?): Visit
    fun save(visit: Visit): Visit
}

interface VisitMenu<Item> {
    fun tags(ids: Set<Int>): List<VisitTaste>
    fun recommendations(tastes: Set<String>): List<Item>
}

class VisitWorkflow<Visit : VisitState, Item>(
    private val visits: VisitStore<Visit>,
    private val findClient: (Int) -> VisitActor,
    private val menu: VisitMenu<Item>,
    private val events: VisitOrderEvents
) {
    fun find(id: Int, clientId: Int?): Visit = (visits.find(id) ?: throw VisitNotFoundException(id))
        .also { VisitRules.requireVisitAccess(it, clientId) }

    fun open(clientId: Int, tableNumber: Int?): Visit {
        VisitRules.requireClient(findClient(clientId))
        return visits.save(visits.newVisit(clientId, tableNumber))
    }

    fun changeTable(id: Int, tableNumber: Int?): Visit {
        val visit = findOpen(id, null)
        visit.tableNumber = tableNumber
        return visits.save(visit)
    }

    fun close(id: Int): Visit {
        val visit = findOpen(id, null)
        visit.status = VisitStatus.CLOSED
        visit.closedAt = LocalDateTime.now()
        visit.replaceTastes(emptyList())
        val saved = visits.save(visit)
        val visitId = requireNotNull(saved.idVisit)
        events.enqueue(VisitOrderEvent(VisitOrderEventType.VISIT_CLOSED, visitId, visitId, saved.clientId))
        return saved
    }

    fun changeTastes(id: Int, ids: Set<Int>, clientId: Int?): Visit {
        val visit = findOpen(id, clientId)
        val tags = if (ids.isEmpty()) emptyList() else menu.tags(ids)
        if (tags.size != ids.size) throw TasteTagsNotFoundException()
        visit.replaceTastes(tags)
        return visits.save(visit)
    }

    fun recommendations(visitId: Int, clientId: Int?): List<Item> {
        val tastes = findOpen(visitId, clientId).tastes().map { it.name }.toSet()
        return if (tastes.isEmpty()) emptyList() else menu.recommendations(tastes)
    }

    private fun findOpen(id: Int, clientId: Int?): Visit = find(id, clientId).also { VisitRules.requireOpen(it, id) }
}
