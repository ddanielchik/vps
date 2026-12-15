package ru.severnoyesiyanieBack.domain.exception

class OrderNotFoundException(id: Int) :
    RuntimeException("Order with ID $id not found")