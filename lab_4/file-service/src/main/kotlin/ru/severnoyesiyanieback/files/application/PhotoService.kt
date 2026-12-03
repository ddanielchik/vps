package ru.severnoyesiyanieback.files.application

import java.util.UUID
import ru.severnoyesiyanieback.files.domain.InvalidPhoto
import ru.severnoyesiyanieback.files.domain.Photo
import ru.severnoyesiyanieback.files.domain.PhotoContent
import ru.severnoyesiyanieback.files.domain.PhotoNotFound
import ru.severnoyesiyanieback.files.domain.UploadForbidden

interface PhotoStorage {
    fun save(photo: PhotoContent)
    fun metadata(id: UUID): Photo?
    fun read(id: UUID): PhotoContent?
    fun isPublished(id: UUID): Boolean
    fun publish(id: UUID)
}

class PhotoService(private val storage: PhotoStorage) {
    fun upload(ownerId: Int, role: String, originalName: String?, bytes: ByteArray): Photo {
        if (role != "CLIENT") throw UploadForbidden()
        if (bytes.size !in 1..MAX_SIZE) throw InvalidPhoto("Photo size must be between 1 byte and 10 MB")
        val mediaType = when {
            bytes.startsWith(0xFF, 0xD8, 0xFF) -> "image/jpeg"
            bytes.startsWith(0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A) -> "image/png"
            else -> throw InvalidPhoto("Upload a JPEG or PNG photo")
        }
        val name = originalName.orEmpty().substringAfterLast('/').substringAfterLast('\\')
            .filterNot { it.isISOControl() }.trim().take(120).ifBlank { "photo" }
        val metadata = Photo(UUID.randomUUID(), ownerId, name, mediaType, bytes.size)
        storage.save(PhotoContent(metadata, bytes))
        return metadata
    }

    fun metadata(id: UUID): Photo = storage.metadata(id) ?: throw PhotoNotFound()

    fun isPublished(id: UUID): Boolean = storage.isPublished(id)

    fun download(id: UUID, viewerId: Int?): PhotoContent {
        val photo = metadata(id)
        if (!storage.isPublished(id) && photo.ownerId != viewerId) throw PhotoNotFound()
        return storage.read(id) ?: throw PhotoNotFound()
    }

    fun publish(id: UUID, ownerId: Int) {
        if (metadata(id).ownerId != ownerId) throw PhotoNotFound()
        storage.publish(id)
    }

    private fun ByteArray.startsWith(vararg signature: Int): Boolean =
        size >= signature.size && signature.indices.all { this[it] == signature[it].toByte() }

    private companion object {
        const val MAX_SIZE = 10 * 1024 * 1024
    }
}
