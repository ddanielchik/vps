package ru.severnoyesiyanieBack.application.port

import ru.severnoyesiyanieBack.application.VisitOrderEvent

fun interface VisitOrderEvents {
    fun enqueue(event: VisitOrderEvent)
}
