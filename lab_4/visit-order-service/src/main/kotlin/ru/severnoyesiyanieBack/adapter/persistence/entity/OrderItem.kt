package ru.severnoyesiyanieBack.adapter.persistence.entity

import jakarta.persistence.*
import jakarta.validation.constraints.Positive
import java.math.BigDecimal


@Entity
@Table(name = "order_items")
class OrderItem(

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_order_item")
    var idItem: Int? = null,

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "id_order", nullable = false)
    var order: Order,

    @field:Positive
    @Column(name = "id_product", nullable = false)
    var menuItemId: Int,

    @Column(name = "unit_price", nullable = false, precision = 10, scale = 2)
    var unitPrice: BigDecimal,

    @field:Positive
    @Column(name = "quantity", nullable = false)
    var quantity: Int,

    @Column(name = "menu_item_name", length = 50)
    var menuItemName: String? = null
)