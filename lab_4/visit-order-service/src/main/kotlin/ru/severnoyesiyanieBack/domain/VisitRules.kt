package ru.severnoyesiyanieBack.domain

import java.time.LocalDateTime
import ru.severnoyesiyanieBack.entity.UserRole
import ru.severnoyesiyanieBack.entity.UserStatus
import ru.severnoyesiyanieBack.entity.VisitStatus
import ru.severnoyesiyanieBack.exception.VisitAlreadyClosedException

data class VisitActor(val id: Int, val role: UserRole, val status: UserStatus)
data class VisitTaste(val id: Int, val name: String)

interface VisitState {
    val idVisit: Int?
    val clientId: Int
    var tableNumber: Int?
    var closedAt: LocalDateTime?
    var status: VisitStatus
    fun tastes(): List<VisitTaste>
    fun replaceTastes(tastes: List<VisitTaste>)
}

enum class VisitRejection { FORBIDDEN, CONFLICT, INVALID_PAGE }
class VisitRejected(val reason: VisitRejection, message: String) : RuntimeException(message)

object VisitRules {
    fun ownVisitsOnly(actor: VisitActor): Int? = actor.id.takeIf { actor.role == UserRole.CLIENT }

    fun requireOpenPermission(actor: VisitActor, clientId: Int) {
        if (actor.role != UserRole.WAITER && (actor.role != UserRole.CLIENT || actor.id != clientId)) {
            throw VisitRejected(VisitRejection.FORBIDDEN, "Only the client or a waiter can open this visit")
        }
    }

    fun requireWaiter(actor: VisitActor) {
        if (actor.role != UserRole.WAITER) {
            throw VisitRejected(VisitRejection.FORBIDDEN, "This action requires the waiter role")
        }
    }

    fun requirePreferencesPermission(actor: VisitActor) {
        if (actor.role != UserRole.CLIENT && actor.role != UserRole.WAITER) {
            throw VisitRejected(VisitRejection.FORBIDDEN, "Only clients and waiters can change preferences")
        }
    }

    fun requireClient(client: VisitActor) {
        if (client.role != UserRole.CLIENT) {
            throw VisitRejected(VisitRejection.CONFLICT, "A visit must belong to a client")
        }
        if (client.status == UserStatus.BLOCKED) {
            throw VisitRejected(VisitRejection.CONFLICT, "Blocked users cannot open visits")
        }
    }

    fun requireVisitAccess(visit: VisitState, clientId: Int?) {
        if (clientId != null && clientId != visit.clientId) {
            throw VisitRejected(VisitRejection.FORBIDDEN, "This visit belongs to another client")
        }
    }

    fun requireOpen(visit: VisitState, id: Int) {
        if (visit.status != VisitStatus.OPEN) throw VisitAlreadyClosedException(id)
    }

    fun requireValidPage(page: Int) {
        if (page < 0) throw VisitRejected(VisitRejection.INVALID_PAGE, "Page must be non-negative")
    }
}
