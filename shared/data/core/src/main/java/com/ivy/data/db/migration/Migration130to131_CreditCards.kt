package com.ivy.data.db.migration

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

/** Adds the optional `credit_cards` table. Existing tables are untouched. */
@Suppress("ClassNaming", "MagicNumber") // project-wide migration naming: Migration<N>to<N+1>_<What>
class Migration130to131_CreditCards : Migration(130, 131) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `credit_cards` (" +
                "`name` TEXT NOT NULL, `network` TEXT NOT NULL, `accountId` TEXT, `currency` TEXT, " +
                "`creditLimit` REAL NOT NULL, `safeSpendCap` REAL, `statementBalance` REAL NOT NULL, " +
                "`statementEpochDay` INTEGER, `statementDay` INTEGER NOT NULL, `dueDay` INTEGER NOT NULL, " +
                "`remindersEnabled` INTEGER NOT NULL, `color` INTEGER NOT NULL, `orderNum` REAL NOT NULL, " +
                "`id` TEXT NOT NULL, PRIMARY KEY(`id`))"
        )
    }
}
