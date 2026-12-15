package ru.severnoyesiyanieback.files.application.port

import java.util.UUID
import ru.severnoyesiyanieback.files.domain.Photo
import ru.severnoyesiyanieback.files.domain.PhotoContent

interface PhotoStorage {
    fun save(photo: PhotoContent)
    fun metadata(id: UUID): Photo?
    fun read(id: UUID): PhotoContent?
    fun isPublished(id: UUID): Boolean
    fun publish(id: UUID)
}
