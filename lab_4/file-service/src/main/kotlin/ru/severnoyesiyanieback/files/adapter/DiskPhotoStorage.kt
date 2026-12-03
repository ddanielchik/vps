package ru.severnoyesiyanieback.files.adapter

import java.io.DataInputStream
import java.io.DataOutputStream
import java.nio.file.Files
import java.nio.file.NoSuchFileException
import java.nio.file.Path
import java.nio.file.StandardCopyOption.ATOMIC_MOVE
import java.nio.file.StandardOpenOption.CREATE
import java.nio.file.StandardOpenOption.WRITE
import java.util.UUID
import org.springframework.beans.factory.annotation.Value
import org.springframework.stereotype.Repository
import ru.severnoyesiyanieback.files.application.PhotoStorage
import ru.severnoyesiyanieback.files.domain.Photo
import ru.severnoyesiyanieback.files.domain.PhotoContent

@Repository
class DiskPhotoStorage(@Value("\${app.file-storage}") directory: String) : PhotoStorage {
    private val root = Files.createDirectories(Path.of(directory))

    override fun save(photo: PhotoContent) {
        val metadata = photo.metadata
        val temporary = Files.createTempFile(root, "photo-", ".tmp")
        try {
            DataOutputStream(Files.newOutputStream(temporary).buffered()).use { output ->
                output.writeInt(metadata.ownerId)
                output.writeUTF(metadata.name)
                output.writeUTF(metadata.mediaType)
                output.writeInt(metadata.size)
                output.write(photo.bytes)
            }
            Files.move(temporary, photoPath(metadata.id), ATOMIC_MOVE)
        } finally {
            Files.deleteIfExists(temporary)
        }
    }

    override fun metadata(id: UUID): Photo? = readPhoto(id) { metadata, _ -> metadata }

    override fun read(id: UUID): PhotoContent? = readPhoto(id) { metadata, input ->
        PhotoContent(metadata, ByteArray(metadata.size).also(input::readFully))
    }

    override fun isPublished(id: UUID): Boolean = Files.isRegularFile(publicationPath(id))

    override fun publish(id: UUID) {
        Files.write(publicationPath(id), byteArrayOf(), CREATE, WRITE)
    }

    private fun <T> readPhoto(id: UUID, read: (Photo, DataInputStream) -> T): T? = try {
        DataInputStream(Files.newInputStream(photoPath(id)).buffered()).use { input ->
            val photo = Photo(id, input.readInt(), input.readUTF(), input.readUTF(), input.readInt())
            read(photo, input)
        }
    } catch (exception: NoSuchFileException) {
        null
    }

    private fun photoPath(id: UUID): Path = root.resolve("$id.photo")

    private fun publicationPath(id: UUID): Path = root.resolve("$id.public")
}
