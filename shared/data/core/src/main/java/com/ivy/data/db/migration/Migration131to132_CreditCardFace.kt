package com.ivy.data.db.migration

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

/** Credit card face, last digits, reminder lead time and cap nudge. Existing rows get the defaults. */
@Suppress("ClassNaming", "MagicNumber") // project-wide migration naming: Migration<N>to<N+1>_<What>
class Migration131to132_CreditCardFace : Migration(131, 132) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE credit_cards ADD COLUMN lastDigits TEXT")
        db.execSQL("ALTER TABLE credit_cards ADD COLUMN face TEXT NOT NULL DEFAULT 'OBSIDIAN'")
        db.execSQL("ALTER TABLE credit_cards ADD COLUMN remindDaysBefore INTEGER NOT NULL DEFAULT 3")
        db.execSQL("ALTER TABLE credit_cards ADD COLUMN capNudgeAt INTEGER")
    }
}
