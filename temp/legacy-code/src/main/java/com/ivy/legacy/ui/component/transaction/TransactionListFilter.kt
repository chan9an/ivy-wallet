package com.ivy.legacy.ui.component.transaction

import androidx.compose.runtime.Immutable
import com.ivy.base.legacy.Transaction
import com.ivy.base.legacy.TransactionHistoryItem
import com.ivy.base.model.TransactionType
import com.ivy.wallet.domain.data.TransactionHistoryDateDivider
import java.util.UUID

/**
 * A local, in-memory filter over an already loaded transaction list (the account/category Transactions screen).
 * An empty set means "everything" for that dimension. Pure, so it is unit-tested without Android.
 */
@Immutable
data class TransactionListFilter(
    val types: Set<TransactionType> = emptySet(),
    val accountIds: Set<UUID> = emptySet(),
    val categoryIds: Set<UUID> = emptySet(),
) {
    val isActive: Boolean get() = types.isNotEmpty() || accountIds.isNotEmpty() || categoryIds.isNotEmpty()

    /** Number of dimensions that narrow the list, e.g. for a badge. */
    val activeCount: Int
        get() = listOf(types, accountIds, categoryIds).count { it.isNotEmpty() }

    fun matches(transaction: Transaction): Boolean =
        (types.isEmpty() || transaction.type in types) &&
            (accountIds.isEmpty() || transaction.accountId in accountIds || transaction.toAccountId in accountIds) &&
            (categoryIds.isEmpty() || transaction.categoryId in categoryIds)

    /**
     * Keeps matching transactions and only the day dividers that still have a transaction under them. (The
     * dividers' totals are not recomputed: callers hide them while [isActive].)
     */
    fun apply(history: List<TransactionHistoryItem>): List<TransactionHistoryItem> {
        if (!isActive) return history
        val result = mutableListOf<TransactionHistoryItem>()
        var pendingDivider: TransactionHistoryDateDivider? = null
        for (item in history) {
            when (item) {
                is TransactionHistoryDateDivider -> pendingDivider = item
                is Transaction -> if (matches(item)) {
                    pendingDivider?.let(result::add)
                    pendingDivider = null
                    result.add(item)
                }
                else -> result.add(item)
            }
        }
        return result
    }
}
