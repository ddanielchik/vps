package ru.severnoyesiyanieBack.review.application.port

import java.util.UUID

fun interface ReviewPhotos {
    fun belongsTo(photoId: UUID, clientId: Int): Boolean
}
