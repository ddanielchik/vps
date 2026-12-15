package ru.severnoyesiyanieBack.adapter.http.dto

import jakarta.validation.constraints.Positive

data class CreateOrderItemRequest(
    @field:Positive
    val menuItemId: Int,

    @field:Positive
    val quantity: Int
)