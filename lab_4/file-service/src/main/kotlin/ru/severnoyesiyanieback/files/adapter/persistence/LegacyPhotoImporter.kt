package ru.severnoyesiyanieback.files.adapter.persistence

import jakarta.annotation.PostConstruct
import java.io.DataInputStream
import java.nio.file.Files
import java.nio.file.Path
import java.util.UUID
import org.springframework.beans.factory.annotation.Value
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty
import org.springframework.boot.sql.init.dependency.DependsOnDatabaseInitialization
import org.springframework.stereotype.Component
import ru.severnoyesiyanieback.files.application.port.PhotoStorage
import ru.severnoyesiyanieback.files.domain.Photo
import ru.severnoyesiyanieback.files.domain.PhotoContent

@Component
@DependsOnDatabaseInitialization
@ConditionalOnProperty(name = ["app.photos.legacy.directory"])
class LegacyPhotoImporter(
    private val storage: PhotoStorage,
    @Value("\${app.photos.legacy.directory}") directory: String
) {
    private val root = Path.of(directory)

    @PostConstruct
    fun importPhotos() {
        Files.newDirectoryStream(root, "*.photo").use { files ->
            files.forEach(::importPhoto)
        }
    }

    private fun importPhoto(path: Path) {
        val id = UUID.fromString(path.fileName.toString().removeSuffix(".photo"))
        if (storage.metadata(id) == null) {
            DataInputStream(Files.newInputStream(path).buffered()).use { input ->
                val photo = Photo(id, input.readInt(), input.readUTF(), input.readUTF(), input.readInt())
                storage.save(PhotoContent(photo, ByteArray(photo.size).also(input::readFully)))
            }
        }
        if (Files.isRegularFile(root.resolve("$id.public"))) storage.publish(id)
    }
}
