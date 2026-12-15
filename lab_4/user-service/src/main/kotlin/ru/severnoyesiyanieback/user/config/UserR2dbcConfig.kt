package ru.severnoyesiyanieback.user.config

import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.data.mapping.model.Property
import org.springframework.data.mapping.model.SimpleTypeHolder
import org.springframework.data.r2dbc.convert.R2dbcCustomConversions
import org.springframework.data.r2dbc.mapping.R2dbcMappingContext
import org.springframework.data.relational.RelationalManagedTypes
import org.springframework.data.relational.core.mapping.BasicRelationalPersistentProperty
import org.springframework.data.relational.core.mapping.NamingStrategy
import org.springframework.data.relational.core.mapping.RelationalPersistentEntity
import org.springframework.data.relational.core.mapping.RelationalPersistentProperty
import ru.severnoyesiyanieback.user.domain.User

@Configuration(proxyBeanMethods = false)
class UserR2dbcConfig {
    @Bean
    fun r2dbcMappingContext(conversions: R2dbcCustomConversions): R2dbcMappingContext =
        UserMappingContext().apply {
            setSimpleTypeHolder(conversions.simpleTypeHolder)
            setManagedTypes(RelationalManagedTypes.fromIterable(listOf(User::class.java)))
        }
}

private class UserMappingContext : R2dbcMappingContext(object : NamingStrategy {
    override fun getTableName(type: Class<*>): String =
        if (type == User::class.java) "users" else super.getTableName(type)
}) {
    override fun createPersistentProperty(
        property: Property,
        owner: RelationalPersistentEntity<*>,
        simpleTypeHolder: SimpleTypeHolder
    ): RelationalPersistentProperty {
        if (owner.type != User::class.java || property.name != User::idUser.name) {
            return super.createPersistentProperty(property, owner, simpleTypeHolder)
        }
        return object : BasicRelationalPersistentProperty(property, owner, simpleTypeHolder, namingStrategy) {
            override fun isIdProperty(): Boolean = true
        }.also(::applyDefaults)
    }
}
