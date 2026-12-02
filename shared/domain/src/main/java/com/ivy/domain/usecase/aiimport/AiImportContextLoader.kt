package com.ivy.domain.usecase.aiimport

import com.ivy.base.threading.DispatchersProvider
import com.ivy.base.time.TimeProvider
import com.ivy.data.db.dao.read.LoanDao
import com.ivy.data.db.dao.read.SettingsDao
import com.ivy.data.repository.AccountRepository
import com.ivy.data.repository.CategoryRepository
import com.ivy.data.repository.CreditCardRepository
import kotlinx.coroutines.withContext
import java.util.Locale
import javax.inject.Inject

/** Reads the user's current accounts, categories, known people and settings from Room. */
class AiImportContextLoader @Inject constructor(
    private val accountRepository: AccountRepository,
    private val categoryRepository: CategoryRepository,
    private val loanDao: LoanDao,
    private val creditCardRepository: CreditCardRepository,
    private val settingsDao: SettingsDao,
    private val timeProvider: TimeProvider,
    private val dispatchers: DispatchersProvider,
) : AiImportContextProvider {
    override suspend fun load(): AiImportContext = withContext(dispatchers.io) {
        val accounts = accountRepository.findAll()
            .sortedBy { it.orderNum }
            .map { AiImportRef(it.id.value, it.name.value, detail = it.asset.code) }
        // Cards are backed by accounts (matched by id), so they are already in `accounts`; remember which ones.
        val cardAccountIds = creditCardRepository.findAll().mapNotNull { it.accountId }.toSet()
        val creditCards = accounts.filter { it.id in cardAccountIds }
        val categories = categoryRepository.findAll()
            .sortedBy { it.orderNum }
            .map { AiImportRef(it.id.value, it.name.value) }
        val people = loanDao.findAll()
            .map { it.name.trim() }
            .filter { it.isNotEmpty() }
            .distinctBy { it.lowercase(Locale.ROOT) }

        AiImportContext(
            accounts = accounts,
            creditCards = creditCards,
            categories = categories,
            people = people,
            baseCurrency = settingsDao.findFirstOrNull()?.currency.orEmpty(),
            now = timeProvider.localNow(),
            zone = timeProvider.getZoneId(),
        )
    }
}
