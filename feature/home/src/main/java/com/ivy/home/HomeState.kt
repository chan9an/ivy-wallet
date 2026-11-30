package com.ivy.home

import androidx.compose.runtime.Immutable
import com.ivy.base.legacy.Theme
import com.ivy.base.legacy.TransactionHistoryItem
import com.ivy.home.customerjourney.CustomerJourneyCardModel
import com.ivy.legacy.data.AppBaseData
import com.ivy.legacy.data.BufferInfo
import com.ivy.legacy.data.LegacyDueSection
import com.ivy.legacy.data.model.TimePeriod
import com.ivy.wallet.domain.pure.data.IncomeExpensePair
import kotlinx.collections.immutable.ImmutableList
import java.math.BigDecimal

@Immutable
data class HomeState(
    val theme: Theme,
    val name: String,

    val period: TimePeriod,
    val baseData: AppBaseData,

    val history: ImmutableList<TransactionHistoryItem>,
    val stats: IncomeExpensePair,

    val balance: BigDecimal,

    val buffer: BufferInfo,

    val upcoming: LegacyDueSection,
    val overdue: LegacyDueSection,

    val customerJourneyCards: ImmutableList<CustomerJourneyCardModel>,
    val hideBalance: Boolean,
    val hideIncome: Boolean,
    val expanded: Boolean,
    val shouldShowAccountSpecificColorInTransactions: Boolean,
    /** Masks money amounts app-wide; toggled by the eye on the balance header. */
    val privacyMode: Boolean,
    /** Empty when the user has no credit cards: the summary card is hidden. */
    val creditCards: ImmutableList<HomeCreditCardUi>,
    /** `null` when nobody owes anything either way: the summary card is hidden. */
    val people: HomePeopleUi?,
)

/** One card's guardrail on Home (see `CreditCardCalculator`). Money is in the card's currency. */
@Immutable
data class HomeCreditCardUi(
    val name: String,
    val currencyPrefix: String,
    val outstanding: BigDecimal,
    val daysUntilDue: Long,
    val isOverdue: Boolean,
    /** Spend / safe cap when a cap is set, otherwise outstanding / limit; may exceed 1. */
    val usedFraction: Float,
    val hasCap: Boolean,
    /** Safe cap left (negative = over the cap), or available credit without a cap. */
    val left: BigDecimal,
    /** [left] spread over the days left in the cycle (incl. today); 0 when over the cap. */
    val perDay: BigDecimal,
    val daysLeftInCycle: Long,
)

@Immutable
data class HomePeopleUi(
    val currencyPrefix: String,
    val owedToYou: BigDecimal,
    val youOwe: BigDecimal,
)
