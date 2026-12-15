package ru.severnoyesiyanieback.user.domain.exception

class UserNotFoundException(userId: Int) : RuntimeException("User with id $userId does not exist")
