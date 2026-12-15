package ru.severnoyesiyanieBack.domain.exception

class VisitNotFoundException(id: Int) :
    RuntimeException("Посещение с ID $id не найдено")