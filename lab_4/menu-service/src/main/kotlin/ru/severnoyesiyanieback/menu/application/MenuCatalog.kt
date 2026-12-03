package ru.severnoyesiyanieback.menu.application

import ru.severnoyesiyanieback.menu.domain.CatalogItem
import ru.severnoyesiyanieback.menu.domain.CatalogTag
import ru.severnoyesiyanieback.menu.domain.InvalidMenuPage
import ru.severnoyesiyanieback.menu.domain.MenuDraft
import ru.severnoyesiyanieback.menu.domain.MenuView
import ru.severnoyesiyanieback.menu.domain.ReferencedMenuItem
import ru.severnoyesiyanieback.menu.domain.ResultSlice
import ru.severnoyesiyanieback.menu.exception.MenuItemNotFoundException
import ru.severnoyesiyanieback.menu.exception.TasteTagsNotFoundException

interface CatalogStorage<Item : CatalogItem<Tag>, Tag : CatalogTag> {
    fun find(id: Int): Item?
    fun page(page: Int, size: Int): ResultSlice<Item>
    fun newItem(draft: MenuDraft, tags: List<Tag>): Item
    fun save(item: Item): Item
    fun delete(item: Item)
    fun tags(ids: Set<Int>): List<Tag>
    fun recommendations(tastes: Set<String>, max: Int): List<Item>
}

class MenuCatalog<Item : CatalogItem<Tag>, Tag : CatalogTag>(private val storage: CatalogStorage<Item, Tag>) {
    fun find(id: Int): MenuView = view(findItem(id))

    fun page(page: Int): ResultSlice<MenuView> {
        if (page < 0) throw InvalidMenuPage()
        val slice = storage.page(page, PAGE_SIZE)
        return ResultSlice(slice.items.map(::view), slice.hasNext)
    }

    fun create(draft: MenuDraft): MenuView = view(storage.save(storage.newItem(draft, findTags(draft.tagIds))))

    fun update(id: Int, draft: MenuDraft): MenuView {
        val item = findItem(id)
        val tags = findTags(draft.tagIds)
        item.name = draft.name
        item.price = draft.price
        item.ingredients = draft.ingredients
        item.tasteTags = tags.toMutableSet()
        return view(storage.save(item))
    }

    fun requireDeletable(referenced: Boolean) {
        if (referenced) throw ReferencedMenuItem()
    }

    fun delete(id: Int) = storage.delete(findItem(id))

    fun tags(ids: Set<Int>): List<Tag> = findTags(ids).sortedBy { it.idTag }

    fun recommend(tastes: Set<String>): List<MenuView> =
        if (tastes.isEmpty()) emptyList() else storage.recommendations(tastes, 50).map(::view)

    private fun findItem(id: Int): Item = storage.find(id) ?: throw MenuItemNotFoundException(id)

    private fun findTags(ids: Set<Int>): List<Tag> {
        if (ids.isEmpty()) return emptyList()
        val tags = storage.tags(ids)
        if (tags.size != ids.size) throw TasteTagsNotFoundException()
        return tags
    }

    private fun view(item: Item) = MenuView(
        requireNotNull(item.idPosition), item.name, item.price, item.ingredients.orEmpty(), item.tasteTags.map { it.name }.sorted()
    )

    companion object {
        const val PAGE_SIZE = 10
    }
}
