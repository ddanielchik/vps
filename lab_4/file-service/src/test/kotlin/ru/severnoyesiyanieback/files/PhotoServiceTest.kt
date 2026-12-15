package ru.severnoyesiyanieback.files

import java.util.UUID
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import org.mockito.Mockito.mock
import org.mockito.Mockito.never
import org.mockito.Mockito.verify
import org.mockito.Mockito.`when`
import org.mockito.Mockito.verifyNoInteractions
import ru.severnoyesiyanieback.files.application.PhotoService
import ru.severnoyesiyanieback.files.application.port.PhotoStorage
import ru.severnoyesiyanieback.files.domain.InvalidPhoto
import ru.severnoyesiyanieback.files.domain.Photo
import ru.severnoyesiyanieback.files.domain.PhotoNotFound

class PhotoServiceTest {
    private val storage = mock(PhotoStorage::class.java)
    private val service = PhotoService(storage)

    @Test
    fun `rejects empty and oversized files without calling the storage`() {
        assertThrows<InvalidPhoto> { service.upload(8, "CLIENT", null, byteArrayOf()) }
        assertThrows<InvalidPhoto> { service.upload(8, "CLIENT", null, ByteArray(10 * 1024 * 1024 + 1)) }
        verifyNoInteractions(storage)
    }

    @Test
    fun `rejects a publication event for another owner's photo`() {
        val id = UUID.randomUUID()
        `when`(storage.metadata(id))
            .thenReturn(Photo(id, 8, "review.png", "image/png", 24))
        assertThrows<PhotoNotFound> { service.publish(id, 9) }
        verify(storage, never()).publish(id)
    }
}
