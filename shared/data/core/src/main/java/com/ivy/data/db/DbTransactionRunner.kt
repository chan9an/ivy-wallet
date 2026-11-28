package com.ivy.data.db

/**
 * Runs [block] in a single atomic database transaction: if it throws, every write made inside is rolled back.
 * An interface so that logic depending on atomicity can be unit-tested without Room.
 */
interface DbTransactionRunner {
    suspend fun <T> runInTransaction(block: suspend () -> T): T
}
