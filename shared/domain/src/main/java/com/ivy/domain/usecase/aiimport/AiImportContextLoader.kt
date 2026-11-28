package com.ivy.domain.usecase.aiimport

import com.ivy.base.threading.DispatchersProvider
import com.ivy.base.time.TimeProvider
import com.ivy.data.db.dao.read.LoanDao
import com.ivy.data.db.dao.read.SettingsDao
import com.ivy.data.repository.AccountRepository
import com.ivy.data.repository.CategoryRepository
import kotlinx.coroutines.withContext
import java.util.Locale
import javax.inject.Inject

/** Reads the user's current accounts, categories, known people and settings from Room. */
class AiImportContextLoader @Inject constructor(
    private val accountRepository: AccountRepository,
    private val categoryRepository: CategoryRepository,
    private val loanDao: LoanDao,
    private val settingsDao: SettingsDao,
    private val timeProvider: TimeProvider,
    private val dispatchers: DispatchersProvider,
) : AiImportContextProvider {
    override suspend fun load(): AiImportContext = withContext(dispatchers.io) {
        val accounts = accountRepository.findAll()
            .sortedBy { it.orderNum }
            .map { AiImportRef(it.id.value, it.name.value, detail = it.asset.code) }
        val categories = categoryRepository.findAll()
            .sortedBy { it.orderNum }
            .map { AiImportRef(it.id.value, it.name.value) }
        val people = loanDao.findAll()
            .map { it.name.trim() }
            .filter { it.isNotEmpty() }
            .distinctBy { it.lowercase(Locale.ROOT) }

        AiImportContext(
            accounts = accounts,
            categories = categories,
            people = people,
            baseCurrency = settingsDao.findFirstOrNull()?.currency.orEmpty(),
            now = timeProvider.localNow(),
            zone = timeProvider.getZoneId(),
        )
    }
}
