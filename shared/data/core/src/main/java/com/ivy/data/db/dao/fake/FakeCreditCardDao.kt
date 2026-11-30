package com.ivy.data.db.dao.fake

import com.ivy.data.db.dao.read.CreditCardDao
import com.ivy.data.db.dao.write.WriteCreditCardDao
import com.ivy.data.db.entity.CreditCardEntity
import org.jetbrains.annotations.VisibleForTesting
import java.util.UUID

@VisibleForTesting
class FakeCreditCardDao : CreditCardDao, WriteCreditCardDao {
    private val items = mutableListOf<CreditCardEntity>()

    override suspend fun findAll(): List<CreditCardEntity> = items.sortedBy { it.orderNum }

    override suspend fun findById(id: UUID): CreditCardEntity? = items.find { it.id == id }

    override suspend fun findMaxOrderNum(): Double? = items.maxOfOrNull { it.orderNum }

    override suspend fun save(value: CreditCardEntity) {
        items.removeIf { it.id == value.id }
        items.add(value)
    }

    override suspend fun saveMany(values: List<CreditCardEntity>) {
        values.forEach { save(it) }
    }

    override suspend fun deleteById(id: UUID) {
        items.removeIf { it.id == id }
    }

    override suspend fun deleteAll() {
        items.clear()
    }
}
