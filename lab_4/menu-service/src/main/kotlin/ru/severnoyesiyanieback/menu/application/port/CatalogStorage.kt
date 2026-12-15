package ru.severnoyesiyanieback.menu.application.port

import ru.severnoyesiyanieback.menu.domain.CatalogItem
import ru.severnoyesiyanieback.menu.domain.CatalogTag
import ru.severnoyesiyanieback.menu.domain.MenuDraft
import ru.severnoyesiyanieback.menu.domain.ResultSlice

interface CatalogStorage<Item : CatalogItem<Tag>, Tag : CatalogTag> {
    fun find(id: Int): Item?
    fun page(page: Int, size: Int): ResultSlice<Item>
    fun newItem(draft: MenuDraft, tags: List<Tag>): Item
    fun save(item: Item): Item
    fun delete(item: Item)
    fun tags(ids: Set<Int>): List<Tag>
    fun recommendations(tastes: Set<String>, max: Int): List<Item>
}
