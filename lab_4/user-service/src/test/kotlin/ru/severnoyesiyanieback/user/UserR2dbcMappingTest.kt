package ru.severnoyesiyanieback.user

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.springframework.data.r2dbc.convert.R2dbcCustomConversions
import org.springframework.data.r2dbc.dialect.PostgresDialect
import ru.severnoyesiyanieback.user.domain.User
import ru.severnoyesiyanieback.user.config.UserR2dbcConfig

class UserR2dbcMappingTest {
    @Test
    fun `domain user maps to the existing PostgreSQL table and primary key`() {
        val conversions = R2dbcCustomConversions.of(PostgresDialect.INSTANCE)
        val context = UserR2dbcConfig().r2dbcMappingContext(conversions)
        context.afterPropertiesSet()

        val mapping = context.getRequiredPersistentEntity(User::class.java)
        val id = mapping.requiredIdProperty

        assertEquals("users", mapping.tableName.reference)
        assertEquals("id_user", id.columnName.reference)
        assertEquals(User::idUser.name, id.name)
        assertEquals("password_hash", mapping.getRequiredPersistentProperty(User::passwordHash.name).columnName.reference)
    }
}
