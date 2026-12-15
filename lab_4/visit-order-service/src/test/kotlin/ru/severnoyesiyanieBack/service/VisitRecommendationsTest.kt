
package ru.severnoyesiyanieBack.service

import ru.severnoyesiyanieBack.adapter.service.VisitService
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertSame
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.mockito.Mockito.doReturn
import org.mockito.Mockito.mock
import org.mockito.Mockito.verify
import org.mockito.Mockito.verifyNoInteractions
import org.mockito.Mockito.verifyNoMoreInteractions
import reactor.core.publisher.Mono
import ru.severnoyesiyanieBack.adapter.http.dto.MenuItemResponse
import ru.severnoyesiyanieBack.adapter.persistence.entity.TastePreference
import ru.severnoyesiyanieBack.adapter.client.UserClient
import ru.severnoyesiyanieBack.adapter.client.MenuClient
import ru.severnoyesiyanieBack.adapter.persistence.entity.Visit
import ru.severnoyesiyanieBack.domain.VisitStatus
import ru.severnoyesiyanieBack.domain.exception.VisitAlreadyClosedException
import ru.severnoyesiyanieBack.domain.exception.VisitNotFoundException
import ru.severnoyesiyanieBack.adapter.persistence.VisitRepository
import java.math.BigDecimal
import java.util.Optional

class VisitRecommendationsTest {

    private val visitRepository = mock(VisitRepository::class.java)
    private val menuClient = mock(MenuClient::class.java)

    private val service = VisitService(
        visitRepository,
        mock(UserClient::class.java),
        menuClient
    )

    @Test
    fun `missing visit is rejected without reading the menu`() {
        doReturn(Optional.empty<Visit>())
            .`when`(visitRepository).findById(404)

        val exception = assertThrows(VisitNotFoundException::class.java) {
            service.getRecommendations(404)
        }

        assertTrue(exception.message.orEmpty().contains("404"))
        verifyNoInteractions(menuClient)
    }

    @Test
    fun `closed visit is rejected even when preferences are empty`() {
        val visit = visit().apply {
            status = VisitStatus.CLOSED
        }

        doReturn(Optional.of(visit))
            .`when`(visitRepository).findById(7)

        assertThrows(VisitAlreadyClosedException::class.java) {
            service.getRecommendations(7)
        }

        verifyNoInteractions(menuClient)
    }

    @Test
    fun `open visit without preferences has no recommendations and skips menu lookup`() {
        doReturn(Optional.of(visit()))
            .`when`(visitRepository).findById(7)

        val result = service.getRecommendations(7)

        assertTrue(result.isEmpty())
        verifyNoInteractions(menuClient)
    }

    @Test
    fun `recommendations pass preferred tastes to menu service`() {
        val visit = visit(
            TastePreference(1, "Sour"),
            TastePreference(2, "Sweet")
        )

        val tastes = setOf("Sour", "Sweet")

        val expected = listOf(
            cocktailResponse(1, listOf("Sour", "Sweet")),
            cocktailResponse(3, listOf("Sweet"))
        )

        doReturn(Optional.of(visit))
            .`when`(visitRepository).findById(7)

        doReturn(Mono.just(expected))
            .`when`(menuClient).getRecommendations(tastes)

        val result = service.getRecommendations(7)

        assertEquals(expected, result)
        assertSame(expected, result)

        verify(visitRepository).findById(7)
        verify(menuClient).getRecommendations(tastes)
        verifyNoMoreInteractions(menuClient)
    }

    @Test
    fun `empty menu result produces no recommendations`() {
        val tastes = setOf("Sour")

        doReturn(Optional.of(visit(TastePreference(1, "Sour"))))
            .`when`(visitRepository).findById(7)

        doReturn(Mono.just(emptyList<MenuItemResponse>()))
            .`when`(menuClient).getRecommendations(tastes)

        val result = service.getRecommendations(7)

        assertTrue(result.isEmpty())

        verify(menuClient).getRecommendations(tastes)
        verifyNoMoreInteractions(menuClient)
    }

    private fun visit(vararg tastes: TastePreference) = Visit(
        idVisit = 7,
        clientId = 1,
        tastePreferences = tastes.toMutableSet()
    )

    private fun cocktailResponse(
        id: Int,
        tastes: List<String>
    ) = MenuItemResponse(
        idPosition = id,
        name = "Cocktail $id",
        price = BigDecimal("450.50"),
        ingredients = "Gin, lime",
        tasteTags = tastes
    )
}
