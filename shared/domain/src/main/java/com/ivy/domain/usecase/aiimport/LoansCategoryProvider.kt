package com.ivy.domain.usecase.aiimport

import java.util.UUID

/** Supplies the category id for loan-linked transactions. */
interface LoansCategoryProvider {
    /** The loans category, created if missing. Call before the batch write transaction. */
    suspend fun resolve(): UUID

    /** The existing loans category, without creating one. */
    suspend fun findExisting(): UUID?
}
