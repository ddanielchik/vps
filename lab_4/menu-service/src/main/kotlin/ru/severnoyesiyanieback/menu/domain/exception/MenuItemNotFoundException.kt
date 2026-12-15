package ru.severnoyesiyanieback.menu.domain.exception

class MenuItemNotFoundException(idPosition: Int) :
    RuntimeException("Cocktail with id $idPosition not found")
