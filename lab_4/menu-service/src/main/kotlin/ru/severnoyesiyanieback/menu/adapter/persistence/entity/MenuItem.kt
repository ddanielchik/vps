package ru.severnoyesiyanieback.menu.adapter.persistence.entity

import jakarta.persistence.*
import ru.severnoyesiyanieback.menu.domain.CatalogItem
import jakarta.validation.constraints.DecimalMin
import jakarta.validation.constraints.NotBlank
import java.math.BigDecimal
import jakarta.validation.constraints.Size


@Entity
@Table(name = "menu")

class MenuItem(
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_position")
    override var idPosition: Int? = null,

    @field:NotBlank
    @field:Size(max = 50)
    @Column(name = "name_product", nullable = false, length = 50)
    override var name: String,

    @field:DecimalMin("0.0")
    @Column(
        name = "price",
        nullable = false,
        precision = 10,
        scale = 2
    )
    override var price: BigDecimal,

    @field:Size(max = 500)
    @Column(name = "ingredients", length = 500)
    override var ingredients: String? = null,


    @ManyToMany(fetch = FetchType.LAZY)
    @JoinTable(
        name = "menu_taste_tags",
        joinColumns = [JoinColumn(name = "id_position")],
        inverseJoinColumns = [JoinColumn(name = "id_tag")]
    )
    override var tasteTags: MutableSet<TasteTag> = mutableSetOf()

) : CatalogItem<TasteTag>
