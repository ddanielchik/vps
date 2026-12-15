package ru.severnoyesiyanieback.files.adapter.http

import io.swagger.v3.oas.annotations.Hidden
import io.swagger.v3.oas.annotations.security.SecurityRequirement
import java.nio.charset.StandardCharsets.UTF_8
import java.util.UUID
import org.springframework.http.ContentDisposition
import org.springframework.http.HttpHeaders
import org.springframework.http.HttpStatus
import org.springframework.http.MediaType
import org.springframework.http.ResponseEntity
import org.springframework.security.core.annotation.AuthenticationPrincipal
import org.springframework.security.oauth2.jwt.Jwt
import org.springframework.web.bind.annotation.ExceptionHandler
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestPart
import org.springframework.web.bind.annotation.ResponseStatus
import org.springframework.web.bind.annotation.RestController
import org.springframework.web.multipart.MultipartFile
import ru.severnoyesiyanieback.files.application.PhotoService
import ru.severnoyesiyanieback.files.domain.InvalidPhoto
import ru.severnoyesiyanieback.files.domain.PhotoNotFound
import ru.severnoyesiyanieback.files.domain.UploadForbidden
import ru.severnoyesiyanieback.security.AccountDirectory

data class UploadedPhoto(val id: UUID, val name: String, val mediaType: String, val size: Int)
data class PhotoOwner(val ownerId: Int)

@RestController
class PhotoController(private val photos: PhotoService, private val accounts: AccountDirectory) {
    @PostMapping("/api/v1/files", consumes = [MediaType.MULTIPART_FORM_DATA_VALUE])
    @ResponseStatus(HttpStatus.CREATED)
    @SecurityRequirement(name = "bearerAuth")
    fun upload(@RequestPart("file") file: MultipartFile, @AuthenticationPrincipal jwt: Jwt): UploadedPhoto {
        val account = accounts.activeAccount(jwt)
        val photo = photos.upload(account.idUser, account.role, file.originalFilename, file.bytes)
        return UploadedPhoto(photo.id, photo.name, photo.mediaType, photo.size)
    }

    @GetMapping("/api/v1/files/{fileId}")
    fun download(@PathVariable fileId: UUID, @AuthenticationPrincipal jwt: Jwt?): ResponseEntity<ByteArray> {
        val viewerId = jwt?.takeUnless { photos.isPublished(fileId) }?.let { accounts.activeAccount(it).idUser }
        val photo = photos.download(fileId, viewerId)
        return ResponseEntity.ok()
            .contentType(MediaType.parseMediaType(photo.metadata.mediaType))
            .contentLength(photo.metadata.size.toLong())
            .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.inline().filename(photo.metadata.name, UTF_8).build().toString())
            .body(photo.bytes)
    }

    @Hidden
    @GetMapping("/internal/v1/files/{fileId}")
    fun owner(@PathVariable fileId: UUID): PhotoOwner = PhotoOwner(photos.metadata(fileId).ownerId)

    @ExceptionHandler(PhotoNotFound::class)
    @ResponseStatus(HttpStatus.NOT_FOUND)
    fun notFound(exception: PhotoNotFound) = mapOf("message" to exception.message)

    @ExceptionHandler(InvalidPhoto::class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    fun invalid(exception: InvalidPhoto) = mapOf("message" to exception.message)

    @ExceptionHandler(UploadForbidden::class)
    @ResponseStatus(HttpStatus.FORBIDDEN)
    fun forbidden(exception: UploadForbidden) = mapOf("message" to exception.message)
}
