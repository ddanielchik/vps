package ru.severnoyesiyanieBack.adapter.persistence.entity

import ru.severnoyesiyanieBack.domain.VisitStatus
import jakarta.persistence.*
import ru.severnoyesiyanieBack.domain.VisitState
import ru.severnoyesiyanieBack.domain.VisitTaste
import jakarta.validation.constraints.Positive
import java.time.LocalDateTime

@Entity
@Table(name = "visits")
class Visit(
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_visit")
    override var idVisit: Int? = null,

    @field:Positive
    @Column(name = "id_user", nullable = false)
    override var clientId: Int,

    @field:Positive
    @Column(name = "table_number")
    override var tableNumber: Int? = null,

    @Column(name = "opened_at", nullable = false)
    var openedAt: LocalDateTime = LocalDateTime.now(),

    @Column(name = "closed_at")
    override var closedAt: LocalDateTime? = null,

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 10)
    override var status: VisitStatus = VisitStatus.OPEN,

    @ElementCollection
    @CollectionTable(name = "visit_taste_preferences", joinColumns = [JoinColumn(name = "id_visit")])
    var tastePreferences: MutableSet<TastePreference> = mutableSetOf()
) : VisitState {
    override fun tastes(): List<VisitTaste> =
        tastePreferences.map { VisitTaste(it.idTag, it.name) }

    override fun replaceTastes(tastes: List<VisitTaste>) {
        tastePreferences.clear()
        tastePreferences.addAll(tastes.map { TastePreference(it.id, it.name) })
    }
}
