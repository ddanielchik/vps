package ru.severnoyesiyanieback.menu.adapter.persistence

import org.springframework.data.domain.PageRequest
import org.springframework.data.domain.Sort
import ru.severnoyesiyanieback.menu.application.port.CatalogStorage
import ru.severnoyesiyanieback.menu.domain.MenuDraft
import ru.severnoyesiyanieback.menu.domain.ResultSlice
import ru.severnoyesiyanieback.menu.adapter.persistence.entity.MenuItem
import ru.severnoyesiyanieback.menu.adapter.persistence.entity.TasteTag

internal class JpaMenuCatalog(
    private val items: MenuItemRepository,
    private val tags: TasteTagRepository
) : CatalogStorage<MenuItem, TasteTag> {
    override fun find(id: Int): MenuItem? = items.findById(id).orElse(null)

    override fun page(page: Int, size: Int): ResultSlice<MenuItem> {
        val slice = items.findAllBy(PageRequest.of(page, size, Sort.by("idPosition")))
        return ResultSlice(slice.content, slice.hasNext())
    }

    override fun newItem(draft: MenuDraft, tags: List<TasteTag>): MenuItem =
        MenuItem(name = draft.name, price = draft.price, ingredients = draft.ingredients, tasteTags = tags.toMutableSet())

    override fun save(item: MenuItem): MenuItem = items.save(item)

    override fun delete(item: MenuItem) = items.delete(item)

    override fun tags(ids: Set<Int>): List<TasteTag> = tags.findAllById(ids)

    override fun recommendations(tastes: Set<String>, max: Int): List<MenuItem> =
        items.findDistinctByTasteTags_NameIn(tastes, PageRequest.of(0, max, Sort.by("idPosition"))).content
}
