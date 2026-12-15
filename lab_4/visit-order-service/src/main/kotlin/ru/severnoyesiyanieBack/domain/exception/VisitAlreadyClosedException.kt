package ru.severnoyesiyanieBack.domain.exception

class VisitAlreadyClosedException(id: Int) :
    RuntimeException("The visit with ID $id is alredy closed")