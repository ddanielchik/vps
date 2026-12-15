package ru.severnoyesiyanieback.files.adapter.persistence

import java.sql.ResultSet
import java.util.UUID
import org.springframework.beans.factory.annotation.Value
import org.springframework.jdbc.core.simple.JdbcClient
import org.springframework.stereotype.Repository
import ru.severnoyesiyanieback.files.application.port.PhotoStorage
import ru.severnoyesiyanieback.files.domain.Photo
import ru.severnoyesiyanieback.files.domain.PhotoContent
import software.amazon.awssdk.core.sync.RequestBody
import software.amazon.awssdk.services.s3.S3Client
import software.amazon.awssdk.services.s3.model.NoSuchKeyException

@Suppress("SqlNoDataSourceInspection")
@Repository
class S3PhotoStorage(
    private val jdbc: JdbcClient,
    private val s3: S3Client,
    @param:Value($$"${app.s3.bucket:review-photos}") private val bucket: String
) : PhotoStorage {
    override fun save(photo: PhotoContent) {
        val metadata = photo.metadata
        val key = "photos/${metadata.id}"
        s3.putObject(
            { request -> request.bucket(bucket).key(key).contentType(metadata.mediaType) },
            RequestBody.fromBytes(photo.bytes)
        )
        jdbc.sql(
            """INSERT INTO photos (id, owner_id, file_name, object_key, media_type, size_bytes)
               VALUES (?, ?, ?, ?, ?, ?)"""
        ).params(metadata.id, metadata.ownerId, metadata.name, key, metadata.mediaType, metadata.size)
            .update()
    }

    override fun metadata(id: UUID): Photo? =
        photoQuery(id).query { row, _ -> row.toPhoto() }.optional().orElse(null)

    override fun read(id: UUID): PhotoContent? {
        val storedPhoto = photoQuery(id).query { row, _ -> row.toPhoto() to row.getString("object_key") }
            .optional().orElse(null) ?: return null
        val (photo, key) = storedPhoto
        return try {
            val bytes = s3.getObjectAsBytes { request -> request.bucket(bucket).key(key) }.asByteArray()
            PhotoContent(photo, bytes)
        } catch (_: NoSuchKeyException) {
            null
        }
    }

    override fun isPublished(id: UUID): Boolean =
        jdbc.sql("SELECT published FROM photos WHERE id = ?").param(id)
            .query { row, _ -> row.getBoolean("published") }.optional().orElse(false)

    override fun publish(id: UUID) {
        jdbc.sql("UPDATE photos SET published = TRUE WHERE id = ?").param(id).update()
    }

    private fun photoQuery(id: UUID) = jdbc.sql(
        "SELECT id, owner_id, file_name, media_type, size_bytes, object_key FROM photos WHERE id = ?"
    ).param(id)

    private fun ResultSet.toPhoto() = Photo(
        getObject("id", UUID::class.java), getInt("owner_id"), getString("file_name"),
        getString("media_type"), getInt("size_bytes")
    )
}
