package ru.severnoyesiyanieback.menu.domain

import java.math.BigDecimal

interface CatalogTag {
    val idTag: Int?
    val name: String
}

interface CatalogItem<Tag : CatalogTag> {
    val idPosition: Int?
    var name: String
    var price: BigDecimal
    var ingredients: String?
    var tasteTags: MutableSet<Tag>
}

data class MenuDraft(val name: String, val price: BigDecimal, val ingredients: String?, val tagIds: Set<Int>)
data class MenuView(
    val id: Int,
    val name: String,
    val price: BigDecimal,
    val ingredients: String,
    val tastes: List<String>
)
data class ResultSlice<T>(val items: List<T>, val hasNext: Boolean)

class InvalidMenuPage : RuntimeException("Page must be non-negative")
class ReferencedMenuItem : RuntimeException("Read older orders first to preserve this menu item name")
