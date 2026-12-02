package com.ivy.accounts

import androidx.compose.runtime.Immutable
import com.ivy.data.model.Reorderable
import com.ivy.legacy.data.model.AccountData
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import java.math.BigDecimal
import java.util.UUID

@Immutable
data class AccountsState(
    val baseCurrency: String,
    val accountsData: ImmutableList<AccountData>,
    val totalBalanceWithExcluded: String,
    val totalBalanceWithExcludedText: String,
    val totalBalanceWithoutExcluded: String,
    val totalBalanceWithoutExcludedText: String,
    val reorderVisible: Boolean,
    val compactAccountsModeEnabled: Boolean,
    val hideTotalBalance: Boolean,
    /** Credit cards, shown in the same hub as the accounts. Accounts backing a card are not in [accountsData]. */
    val cards: ImmutableList<AccountCardUi> = persistentListOf(),
    val cardReorderVisible: Boolean = false,
)

/** One credit card row of the Accounts hub. Money is in the card's currency. */
@Immutable
data class AccountCardUi(
    val id: UUID,
    val name: String,
    val lastDigits: String,
    val currencyPrefix: String,
    val outstanding: BigDecimal,
    val limit: BigDecimal,
    /** Outstanding / limit, 0..1 (clamped); 0 without a limit. */
    val utilization: Float,
    val daysUntilDue: Long,
    val isOverdue: Boolean,
    override val orderNum: Double,
) : Reorderable
