package ru.severnoyesiyanieback.menu.adapter.persistence

import org.springframework.data.jpa.repository.JpaRepository
import ru.severnoyesiyanieback.menu.adapter.persistence.entity.TasteTag

interface TasteTagRepository : JpaRepository<TasteTag, Int> {
}
