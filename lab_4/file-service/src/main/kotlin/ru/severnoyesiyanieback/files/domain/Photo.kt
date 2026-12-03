package ru.severnoyesiyanieback.files.domain

import java.util.UUID

data class Photo(val id: UUID, val ownerId: Int, val name: String, val mediaType: String, val size: Int)
data class PhotoContent(val metadata: Photo, val bytes: ByteArray)

class PhotoNotFound : RuntimeException("Photo not found")
class UploadForbidden : RuntimeException("Only a client can upload a review photo")
class InvalidPhoto(message: String) : RuntimeException(message)
