package ru.severnoyesiyanieBack.application.port

import ru.severnoyesiyanieBack.domain.VisitState

interface VisitStore<Visit : VisitState> {
    fun find(id: Int): Visit?
    fun newVisit(clientId: Int, tableNumber: Int?): Visit
    fun save(visit: Visit): Visit
}
