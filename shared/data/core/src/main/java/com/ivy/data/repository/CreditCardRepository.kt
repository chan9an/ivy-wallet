package com.ivy.data.repository

import com.ivy.base.threading.DispatchersProvider
import com.ivy.data.DataObserver
import com.ivy.data.DataWriteEvent
import com.ivy.data.db.dao.read.CreditCardDao
import com.ivy.data.db.dao.write.WriteCreditCardDao
import com.ivy.data.db.entity.CreditCardEntity
import kotlinx.coroutines.withContext
import java.util.UUID
import javax.inject.Inject

/** The `credit_cards` table on the IO dispatcher. New cards go to the end of the list. */
class CreditCardRepository @Inject constructor(
    private val creditCardDao: CreditCardDao,
    private val writeCreditCardDao: WriteCreditCardDao,
    private val dispatchers: DispatchersProvider,
    private val dataObserver: DataObserver = DataObserver(),
) {
    suspend fun findAll(): List<CreditCardEntity> = withContext(dispatchers.io) { creditCardDao.findAll() }

    suspend fun findById(id: UUID): CreditCardEntity? = withContext(dispatchers.io) { creditCardDao.findById(id) }

    suspend fun nextOrderNum(): Double = withContext(dispatchers.io) { (creditCardDao.findMaxOrderNum() ?: -1.0) + 1 }

    suspend fun save(card: CreditCardEntity) {
        withContext(dispatchers.io) { writeCreditCardDao.save(card) }
        dataObserver.post(DataWriteEvent.CreditCardsChanged)
    }

    suspend fun delete(id: UUID) {
        withContext(dispatchers.io) { writeCreditCardDao.deleteById(id) }
        dataObserver.post(DataWriteEvent.CreditCardsChanged)
    }
}
