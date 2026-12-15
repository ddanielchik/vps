package ru.severnoyesiyanieBack.application.port

import ru.severnoyesiyanieBack.domain.VisitTaste

interface VisitMenu<Item> {
    fun tags(ids: Set<Int>): List<VisitTaste>
    fun recommendations(tastes: Set<String>): List<Item>
}
