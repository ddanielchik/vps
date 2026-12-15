package ru.severnoyesiyanieback.menu.adapter.service

import org.springframework.data.domain.PageRequest
import org.springframework.data.domain.Slice
import org.springframework.data.domain.SliceImpl
import org.springframework.data.domain.Sort
import org.springframework.http.HttpStatus
import org.springframework.stereotype.Service
import org.springframework.transaction.PlatformTransactionManager
import org.springframework.transaction.support.TransactionTemplate
import org.springframework.web.server.ResponseStatusException
import reactor.core.publisher.Flux
import reactor.core.publisher.Mono
import reactor.core.scheduler.Schedulers
import ru.severnoyesiyanieback.menu.application.MenuCatalog
import ru.severnoyesiyanieback.menu.adapter.client.VisitOrderClient
import ru.severnoyesiyanieback.menu.domain.InvalidMenuPage
import ru.severnoyesiyanieback.menu.domain.MenuDraft
import ru.severnoyesiyanieback.menu.domain.MenuView
import ru.severnoyesiyanieback.menu.domain.ReferencedMenuItem
import ru.severnoyesiyanieback.menu.adapter.http.dto.CreateMenuItemRequest
import ru.severnoyesiyanieback.menu.adapter.http.dto.MenuItemResponse
import ru.severnoyesiyanieback.menu.adapter.http.dto.TasteTagResponse
import ru.severnoyesiyanieback.menu.adapter.persistence.JpaMenuCatalog
import ru.severnoyesiyanieback.menu.adapter.persistence.MenuItemRepository
import ru.severnoyesiyanieback.menu.adapter.persistence.TasteTagRepository

@Service
class MenuItemService(
    menuItemRepository: MenuItemRepository,
    tasteTagRepository: TasteTagRepository,
    private val visitOrderClient: VisitOrderClient,
    transactionManager: PlatformTransactionManager
) {
    private val catalog = MenuCatalog(JpaMenuCatalog(menuItemRepository, tasteTagRepository))
    private val writeTransaction = TransactionTemplate(transactionManager)
    private val readTransaction = TransactionTemplate(transactionManager).apply { isReadOnly = true }

    fun getMenuItemById(idPosition: Int): Mono<MenuItemResponse> =
        inTransaction(readOnly = true) { toResponse(catalog.find(idPosition)) }

    fun getAllMenuItems(page: Int): Mono<Slice<MenuItemResponse>> = inTransaction<Slice<MenuItemResponse>>(readOnly = true) {
        val result = catalog.page(page)
        SliceImpl(result.items.map(::toResponse), PageRequest.of(page, MenuCatalog.PAGE_SIZE, Sort.by("idPosition")), result.hasNext)
    }.onErrorMap(InvalidMenuPage::class.java) { ResponseStatusException(HttpStatus.BAD_REQUEST, it.message) }

    fun createMenuItem(request: CreateMenuItemRequest): Mono<MenuItemResponse> =
        inTransaction { toResponse(catalog.create(request.draft())) }

    fun updateMenuItem(idPosition: Int, request: CreateMenuItemRequest): Mono<MenuItemResponse> =
        inTransaction { toResponse(catalog.update(idPosition, request.draft())) }

    fun deleteMenuItem(idPosition: Int): Mono<Void> = getMenuItemById(idPosition).flatMap {
        visitOrderClient.hasMenuItemsWithoutName(idPosition)
            .switchIfEmpty(Mono.error(IllegalStateException("Empty reference check response")))
            .onErrorMap { ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Cannot check menu references", it) }
            .flatMap { inUse ->
                catalog.requireDeletable(inUse)
                inTransaction { catalog.delete(idPosition) }.then()
            }
    }.onErrorMap(ReferencedMenuItem::class.java) { ResponseStatusException(HttpStatus.CONFLICT, it.message) }

    fun getTagsByIds(ids: Set<Int>): Flux<TasteTagResponse> = inTransaction(readOnly = true) {
        catalog.tags(ids).map { TasteTagResponse(requireNotNull(it.idTag), it.name) }
    }.flatMapMany { Flux.fromIterable(it) }

    fun getRecommendedMenuItems(preferredTastes: Set<String>): Flux<MenuItemResponse> =
        inTransaction(readOnly = true) { catalog.recommend(preferredTastes).map(::toResponse) }
            .flatMapMany { Flux.fromIterable(it) }

    private fun CreateMenuItemRequest.draft() = MenuDraft(name, price, ingredients, tasteTagIds)

    private fun toResponse(item: MenuView) = MenuItemResponse.Builder()
        .idPosition(item.id)
        .name(item.name)
        .price(item.price)
        .ingredients(item.ingredients)
        .tasteTags(item.tastes)
        .build()

    private fun <T : Any> inTransaction(readOnly: Boolean = false, action: () -> T): Mono<T> =
        Mono.fromCallable {
            val transaction = if (readOnly) readTransaction else writeTransaction
            requireNotNull(transaction.execute { action() })
        }.subscribeOn(Schedulers.boundedElastic())
}
