package com.ivy.data.db

import androidx.room.withTransaction
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Inject

class RoomDbTransactionRunner @Inject constructor(
    private val db: IvyRoomDatabase,
) : DbTransactionRunner {
    override suspend fun <T> runInTransaction(block: suspend () -> T): T = db.withTransaction { block() }
}

@Module
@InstallIn(SingletonComponent::class)
abstract class DbTransactionModule {
    @Binds
    abstract fun bindDbTransactionRunner(impl: RoomDbTransactionRunner): DbTransactionRunner
}
